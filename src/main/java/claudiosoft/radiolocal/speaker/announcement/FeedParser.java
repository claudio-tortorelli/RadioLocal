package claudiosoft.radiolocal.speaker.announcement;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/**
 * Lettura di feed RSS e Atom con il solo parser XML di Java.
 */
final class FeedParser {

    private static final Pattern LINK_TAG = Pattern.compile("<link\\b[^>]*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern FEED_TYPE = Pattern.compile("type\\s*=\\s*[\"']application/(rss|atom)\\+xml[\"']",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern HREF = Pattern.compile("href\\s*=\\s*[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);
    private static final Pattern ENCODING = Pattern.compile("<\\?xml[^>]*encoding\\s*=\\s*[\"']([^\"']+)[\"']");
    // "&" che non inizia una delle entità ammesse in XML
    private static final Pattern BARE_AMPERSAND = Pattern.compile("&(?!(amp|lt|gt|quot|apos|#\\d+|#x[0-9a-fA-F]+);)");
    private static final Pattern ENTITY = Pattern.compile("&(#x[0-9a-fA-F]{1,6}|#\\d{1,7}|[a-zA-Z]{2,8});");
    private static final Map<String, String> ENTITIES = Map.ofEntries(
            Map.entry("amp", "&"), Map.entry("quot", "\""), Map.entry("apos", "'"), Map.entry("nbsp", " "),
            Map.entry("lt", "<"), Map.entry("gt", ">"), Map.entry("agrave", "à"), Map.entry("egrave", "è"),
            Map.entry("eacute", "é"), Map.entry("igrave", "ì"), Map.entry("ograve", "ò"), Map.entry("ugrave", "ù"),
            Map.entry("Egrave", "È"), Map.entry("rsquo", "’"), Map.entry("lsquo", "‘"), Map.entry("ldquo", "“"),
            Map.entry("rdquo", "”"), Map.entry("laquo", "«"), Map.entry("raquo", "»"), Map.entry("hellip", "…"),
            Map.entry("ndash", "–"), Map.entry("mdash", "—"), Map.entry("euro", "€"));

    private FeedParser() {
    }

    /**
     * @return le notizie nell'ordine del feed
     * @throws IOException se il contenuto non è un feed leggibile
     */
    static List<NewsItem> parse(byte[] content) throws IOException {
        Document document;
        try {
            document = read(content);
        } catch (SAXException first) {
            // molti feed contengono "&" isolati o entità HTML: si ritenta
            try {
                document = read(repair(content));
            } catch (SAXException second) {
                throw new IOException("feed non leggibile", second);
            }
        }
        String root = document.getDocumentElement().getTagName().toLowerCase(java.util.Locale.ROOT);
        if (!root.equals("rss") && !root.equals("feed") && !root.equals("rdf:rdf")) {
            throw new IOException("il documento non è un feed: " + root);
        }
        List<NewsItem> items = new ArrayList<>();
        NodeList nodes = document.getElementsByTagName(root.equals("feed") ? "entry" : "item");
        for (int i = 0; i < nodes.getLength(); i++) {
            Element element = (Element) nodes.item(i);
            String title = clean(child(element, "title"));
            if (title.isEmpty()) {
                continue;
            }
            String publisher = clean(child(element, "source"));
            // Google News aggiunge " - Testata" in coda al titolo
            if (!publisher.isEmpty() && title.endsWith(" - " + publisher)) {
                title = title.substring(0, title.length() - publisher.length() - 3).trim();
            }
            String description = clean(firstOf(element, "description", "summary", "content"));
            items.add(new NewsItem(title, description, publisher.isEmpty() ? null : publisher,
                    date(firstOf(element, "pubDate", "published", "updated", "dc:date"))));
        }
        return items;
    }

    /**
     * @return l'indirizzo del feed dichiarato da una pagina HTML, o null
     */
    static URI discover(byte[] page, URI base) {
        Matcher link = LINK_TAG.matcher(new String(page, StandardCharsets.UTF_8));
        while (link.find()) {
            String tag = link.group();
            Matcher href = HREF.matcher(tag);
            if (FEED_TYPE.matcher(tag).find() && href.find()) {
                try {
                    URI found = base.resolve(decodeEntities(href.group(1)));
                    if ("http".equals(found.getScheme()) || "https".equals(found.getScheme())) {
                        return found;
                    }
                } catch (IllegalArgumentException ex) {
                    // indirizzo scritto male: si prova il successivo
                }
            }
        }
        return null;
    }

    private static Document read(byte[] content) throws IOException, SAXException {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            // il contenuto arriva dalla rete: niente DTD né entità esterne
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setExpandEntityReferences(false);
            DocumentBuilder builder = factory.newDocumentBuilder();
            builder.setErrorHandler(new DefaultHandler());
            int start = 0;
            // righe vuote o BOM prima di "<?xml" sono un errore per il parser
            while (start < content.length && content[start] != '<') {
                start++;
            }
            return builder.parse(new ByteArrayInputStream(content, start, content.length - start));
        } catch (ParserConfigurationException ex) {
            throw new IOException(ex);
        }
    }

    private static byte[] repair(byte[] content) {
        String head = new String(content, 0, Math.min(content.length, 200), StandardCharsets.ISO_8859_1);
        Matcher declared = ENCODING.matcher(head);
        Charset charset = StandardCharsets.UTF_8;
        if (declared.find() && Charset.isSupported(declared.group(1))) {
            charset = Charset.forName(declared.group(1));
        }
        String text = new String(content, charset);
        // anche i caratteri di controllo non sono ammessi in XML
        text = text.replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]", "");
        return BARE_AMPERSAND.matcher(text).replaceAll("&amp;").getBytes(charset);
    }

    private static String child(Element element, String name) {
        for (Node node = element.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node.getNodeType() == Node.ELEMENT_NODE && name.equals(node.getNodeName())) {
                return node.getTextContent();
            }
        }
        return "";
    }

    private static String firstOf(Element element, String... names) {
        for (String name : names) {
            String value = child(element, name);
            if (!value.isBlank()) {
                return value;
            }
        }
        return "";
    }

    private static String clean(String value) {
        String text = decodeEntities(value).replaceAll("<[^>]*>", " ");
        return text.replaceAll("[\\s\\u00A0]+", " ").trim();
    }

    private static String decodeEntities(String value) {
        Matcher m = ENTITY.matcher(value);
        StringBuilder result = new StringBuilder();
        while (m.find()) {
            String name = m.group(1);
            String replacement = m.group();
            if (name.startsWith("#")) {
                boolean hex = name.startsWith("#x");
                int code = Integer.parseInt(name.substring(hex ? 2 : 1), hex ? 16 : 10);
                if (Character.isValidCodePoint(code)) {
                    replacement = Character.toString(code);
                }
            } else if (ENTITIES.containsKey(name)) {
                replacement = ENTITIES.get(name);
            }
            m.appendReplacement(result, Matcher.quoteReplacement(replacement));
        }
        m.appendTail(result);
        return result.toString();
    }

    private static java.time.Instant date(String value) {
        String text = value.trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return ZonedDateTime.parse(text, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
        } catch (DateTimeParseException rfc) {
            try {
                return OffsetDateTime.parse(text).toInstant();
            } catch (DateTimeParseException iso) {
                return null;
            }
        }
    }
}
