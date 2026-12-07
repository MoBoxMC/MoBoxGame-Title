package org.moboxmc.MoBoxGame.Title.Config;

import org.moboxmc.MoBoxGame.Lib.Config.Config;

/**
 * MySQL 配置快照。
 *
 * <p>该对象包含密码，但插件不会把密码或完整字段写入日志。</p>
 */
public final class DatabaseSettings {
    private final int configVersion;
    private final String host;
    private final int port;
    private final String database;
    private final String username;
    private final String password;
    private final String tablePrefix;
    private final boolean autoCreateTables;
    private final int poolMaxSize;
    private final int borrowTimeoutMillis;
    private final int connectTimeoutMillis;
    private final int socketTimeoutMillis;
    private final boolean useSsl;
    private final boolean useUnicode;
    private final String characterEncoding;
    private final String serverTimezone;

    private DatabaseSettings(int configVersion,String host,int port,String database,String username,
                             String password,String tablePrefix,boolean autoCreateTables,int poolMaxSize,
                             int borrowTimeoutMillis,int connectTimeoutMillis,int socketTimeoutMillis,
                             boolean useSsl,boolean useUnicode,String characterEncoding,String serverTimezone) {
        this.configVersion = configVersion;
        this.host = host;
        this.port = port;
        this.database = database;
        this.username = username;
        this.password = password;
        this.tablePrefix = tablePrefix;
        this.autoCreateTables = autoCreateTables;
        this.poolMaxSize = poolMaxSize;
        this.borrowTimeoutMillis = borrowTimeoutMillis;
        this.connectTimeoutMillis = connectTimeoutMillis;
        this.socketTimeoutMillis = socketTimeoutMillis;
        this.useSsl = useSsl;
        this.useUnicode = useUnicode;
        this.characterEncoding = characterEncoding;
        this.serverTimezone = serverTimezone;
    }

    public static DatabaseSettings load(Config config) {
        if (config == null) {
            throw new IllegalArgumentException("mysql.yml 不能为空");
        }
        int version = config.getInt("config-version",-1);
        if (version != 1) {
            throw new IllegalArgumentException("mysql.yml 的 config-version 必须为 1，当前为 " + version);
        }
        String host = text(config.getString("host","127.0.0.1"));
        if (host.contains("/") || host.contains("?") || host.contains(";")) {
            throw new IllegalArgumentException("mysql.yml 的 host 配置无效");
        }
        int port = config.getInt("port",3306);
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("mysql.yml 的 port 必须位于 1-65535");
        }
        String database = text(config.getString("database","moboxgame"));
        if (!database.matches("[A-Za-z0-9_]+")) {
            throw new IllegalArgumentException("mysql.yml 的 database 只能包含字母、数字和下划线");
        }
        String tablePrefix = text(config.getString("table-prefix","moboxgame_title_"));
        if (!tablePrefix.matches("[A-Za-z0-9_]*") || tablePrefix.length() > 24) {
            throw new IllegalArgumentException("mysql.yml 的 table-prefix 只能包含字母、数字和下划线，且最长 24 个字符");
        }
        int poolMax = config.getInt("pool.max-size",4);
        int borrowTimeout = config.getInt("pool.borrow-timeout-millis",5000);
        int connectTimeout = config.getInt("pool.connect-timeout-millis",5000);
        int socketTimeout = config.getInt("pool.socket-timeout-millis",10000);
        if (poolMax < 1 || poolMax > 32) {
            throw new IllegalArgumentException("mysql.yml 的 pool.max-size 必须位于 1-32");
        }
        if (borrowTimeout < 100 || borrowTimeout > 60000) {
            throw new IllegalArgumentException("mysql.yml 的 pool.borrow-timeout-millis 必须位于 100-60000");
        }
        if (connectTimeout < 1000 || connectTimeout > 60000) {
            throw new IllegalArgumentException("mysql.yml 的 pool.connect-timeout-millis 必须位于 1000-60000");
        }
        if (socketTimeout < 1000 || socketTimeout > 120000) {
            throw new IllegalArgumentException("mysql.yml 的 pool.socket-timeout-millis 必须位于 1000-120000");
        }
        String encoding = text(config.getString("properties.character-encoding","utf8"));
        if (!encoding.matches("[A-Za-z0-9_-]+")) {
            throw new IllegalArgumentException("mysql.yml 的 properties.character-encoding 配置无效");
        }
        String timezone = config.getString("properties.server-timezone","").trim();
        if (!timezone.isEmpty() && !timezone.matches("[A-Za-z0-9_+\\-/:]+")) {
            throw new IllegalArgumentException("mysql.yml 的 properties.server-timezone 配置无效");
        }
        return new DatabaseSettings(version,host,port,database,
                config.getString("username","root"),config.getString("password",""),
                tablePrefix,config.getBoolean("auto-create-tables",true),poolMax,
                borrowTimeout,connectTimeout,socketTimeout,
                config.getBoolean("properties.use-ssl",false),
                config.getBoolean("properties.use-unicode",true),encoding,timezone);
    }

    private static String text(String value) {
        if (value == null) {
            return "";
        }
        return value.trim();
    }

    public int getConfigVersion() {
        return configVersion;
    }

    public String getHost() {
        return host;
    }

    public int getPort() {
        return port;
    }

    public String getDatabase() {
        return database;
    }

    public String getUsername() {
        return username;
    }

    public String getPassword() {
        return password;
    }

    public String getTablePrefix() {
        return tablePrefix;
    }

    public String getSelectionTable() {
        return tablePrefix + "selections";
    }

    public boolean isAutoCreateTables() {
        return autoCreateTables;
    }

    public int getPoolMaxSize() {
        return poolMaxSize;
    }

    public int getBorrowTimeoutMillis() {
        return borrowTimeoutMillis;
    }

    public int getConnectTimeoutMillis() {
        return connectTimeoutMillis;
    }

    public int getSocketTimeoutMillis() {
        return socketTimeoutMillis;
    }

    public boolean isUseSsl() {
        return useSsl;
    }

    public boolean isUseUnicode() {
        return useUnicode;
    }

    public String getCharacterEncoding() {
        return characterEncoding;
    }

    public String getServerTimezone() {
        return serverTimezone;
    }

    public String getJdbcUrl() {
        StringBuilder url = new StringBuilder("jdbc:mysql://");
        url.append(host).append(':').append(port).append('/').append(database)
                .append("?useUnicode=").append(useUnicode)
                .append("&characterEncoding=").append(characterEncoding)
                .append("&useSSL=").append(useSsl)
                .append("&connectTimeout=").append(connectTimeoutMillis)
                .append("&socketTimeout=").append(socketTimeoutMillis);
        if (!serverTimezone.isEmpty()) {
            url.append("&serverTimezone=").append(serverTimezone);
        }
        return url.toString();
    }

    public String safeDescription() {
        return host + ":" + port + "/" + database + "，表 " + getSelectionTable();
    }
}