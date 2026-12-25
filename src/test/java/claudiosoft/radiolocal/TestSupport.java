package claudiosoft.radiolocal;

import claudiosoft.commons.BasicLogger;
import java.io.File;

public final class TestSupport {

    private TestSupport() {
    }

    /**
     * Le classi leggono RadioLocal.logger in un campo statico: va impostato
     * prima di usarle.
     */
    public static synchronized void initLogger() throws Exception {
        if (RadioLocal.logger == null) {
            new File("target").mkdirs();
            RadioLocal.logger = BasicLogger.get(BasicLogger.LogLevel.NORMAL, "test", new File("target/test.log"));
        }
    }
}
