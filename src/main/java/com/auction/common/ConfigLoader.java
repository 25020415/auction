package com.auction.common;
import java.io.InputStream;
import java.util.Properties;
public class ConfigLoader {
    private static Properties props = new Properties();
    static {
        // Load từ file config.properties nằm trong resources
        try (InputStream is = ConfigLoader.class.getClassLoader().getResourceAsStream("config.properties")) {
            if (is != null) props.load(is);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    public static String getHost() { return props.getProperty("server.host", "127.0.0.1"); }
    public static int getPort() {
        return Integer.parseInt(props.getProperty("server.port", "9999"));
    }
}
