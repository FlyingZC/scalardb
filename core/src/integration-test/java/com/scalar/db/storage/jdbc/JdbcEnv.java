package com.scalar.db.storage.jdbc; // JDBC存储实现的包声明，包含JDBC数据库相关的测试环境配置类

import com.scalar.db.config.DatabaseConfig; // 导入ScalarDB数据库配置类，用于构建数据库连接属性
import java.util.Properties; // 导入Java属性类，用于存储键值对形式的配置信息

public final class JdbcEnv { // JdbcEnv类：JDBC测试环境配置工具类，负责提供测试所需的数据库属性配置和数据库类型判断
  private static final String PROP_JDBC_URL = "scalardb.jdbc.url"; // JDBC URL的系统属性键名，用于从系统属性中获取数据库连接地址
  private static final String PROP_JDBC_USERNAME = "scalardb.jdbc.username"; // JDBC用户名的系统属性键名，用于从系统属性中获取管理员用户名
  private static final String PROP_JDBC_PASSWORD = "scalardb.jdbc.password"; // JDBC密码的系统属性键名，用于从系统属性中获取管理员密码
  private static final String PROP_JDBC_NORMAL_USERNAME = "scalardb.jdbc.normal_username"; // 普通用户名的系统属性键名，用于从系统属性中获取普通用户名（用于权限测试）
  private static final String PROP_JDBC_NORMAL_PASSWORD = "scalardb.jdbc.normal_password"; // 普通密码的系统属性键名，用于从系统属性中获取普通用户密码（用于权限测试）

  private static final String DEFAULT_JDBC_URL = "jdbc:postgresql://localhost:5432/"; // 默认JDBC URL，指向本地PostgreSQL数据库
  private static final String DEFAULT_JDBC_USERNAME = "postgres"; // 默认管理员用户名，PostgreSQL的默认超级用户
  private static final String DEFAULT_JDBC_PASSWORD = "postgres"; // 默认管理员密码，PostgreSQL的默认密码
  private static final String DEFAULT_JDBC_NORMAL_USERNAME = "test"; // 默认普通用户名，用于权限测试的测试用户
  private static final String DEFAULT_JDBC_NORMAL_PASSWORD = "test"; // 默认普通密码，用于权限测试的测试密码

  private JdbcEnv() {} // 私有构造函数，防止实例化，该类仅作为工具类提供静态方法

  public static Properties getProperties(String testName) { // 获取管理员权限的数据库配置属性，参数testName用于区分不同测试的命名空间
    String jdbcUrl = System.getProperty(PROP_JDBC_URL, DEFAULT_JDBC_URL); // 从系统属性获取JDBC URL，如果未设置则使用默认的PostgreSQL URL
    String username = System.getProperty(PROP_JDBC_USERNAME, DEFAULT_JDBC_USERNAME); // 从系统属性获取管理员用户名，如果未设置则使用默认的postgres
    String password = System.getProperty(PROP_JDBC_PASSWORD, DEFAULT_JDBC_PASSWORD); // 从系统属性获取管理员密码，如果未设置则使用默认的postgres

    Properties properties = new Properties(); // 创建新的Properties对象用于存储数据库配置
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, jdbcUrl); // 设置数据库连接点，即JDBC URL
    properties.setProperty(DatabaseConfig.USERNAME, username); // 设置数据库用户名
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 设置数据库密码
    properties.setProperty(DatabaseConfig.STORAGE, "jdbc"); // 指定存储类型为JDBC
    properties.setProperty(DatabaseConfig.CROSS_PARTITION_SCAN, "true"); // 启用跨分区扫描功能，允许扫描多个分区
    properties.setProperty(DatabaseConfig.CROSS_PARTITION_SCAN_FILTERING, "true"); // 启用跨分区扫描时的过滤功能，在应用层进行过滤
    properties.setProperty(DatabaseConfig.CROSS_PARTITION_SCAN_ORDERING, "true"); // 启用跨分区扫描时的排序功能，在应用层进行排序

    // Add testName as a metadata schema suffix // 添加测试名称作为元数据命名空间的后缀，确保不同测试使用独立的命名空间
    properties.setProperty( // 设置系统命名空间名称，使用默认命名空间名加上测试名作为后缀
        DatabaseConfig.SYSTEM_NAMESPACE_NAME, // 配置键：系统命名空间名称
        DatabaseConfig.DEFAULT_SYSTEM_NAMESPACE_NAME + "_" + testName); // 配置值：默认系统命名空间名_测试名

    // Metadata cache expiration time // 设置元数据缓存过期时间
    properties.setProperty(DatabaseConfig.METADATA_CACHE_EXPIRATION_TIME_SECS, "1"); // 设置元数据缓存过期时间为1秒，确保测试中元数据变更能快速生效

    return properties; // 返回配置好的Properties对象
  }

  public static Properties getPropertiesForNormalUser(String testName) { // 获取普通用户权限的数据库配置属性，参数testName用于区分不同测试的命名空间
    String username = System.getProperty(PROP_JDBC_NORMAL_USERNAME, DEFAULT_JDBC_NORMAL_USERNAME); // 从系统属性获取普通用户名，如果未设置则使用默认的test
    String password = System.getProperty(PROP_JDBC_NORMAL_PASSWORD, DEFAULT_JDBC_NORMAL_PASSWORD); // 从系统属性获取普通密码，如果未设置则使用默认的test

    Properties properties = getProperties(testName); // 获取基础配置属性（包含管理员配置）
    properties.setProperty(DatabaseConfig.USERNAME, username); // 覆盖用户名为普通用户名
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 覆盖密码为普通密码

    return properties; // 返回配置好的普通用户Properties对象
  }

  public static boolean isOracle() { // 判断当前数据库是否为Oracle数据库
    return System.getProperty(PROP_JDBC_URL, DEFAULT_JDBC_URL).startsWith("jdbc:oracle:"); // 检查JDBC URL是否以jdbc:oracle:开头
  }

  public static boolean isSqlServer() { // 判断当前数据库是否为SQL Server数据库
    return System.getProperty(PROP_JDBC_URL, DEFAULT_JDBC_URL).startsWith("jdbc:sqlserver:"); // 检查JDBC URL是否以jdbc:sqlserver:开头
  }

  public static boolean isSqlite() { // 判断当前数据库是否为SQLite数据库
    return System.getProperty(PROP_JDBC_URL, DEFAULT_JDBC_URL).startsWith("jdbc:sqlite:"); // 检查JDBC URL是否以jdbc:sqlite:开头
  }

  public static boolean isDb2() { // 判断当前数据库是否为IBM DB2数据库
    return System.getProperty(PROP_JDBC_URL, DEFAULT_JDBC_URL).startsWith("jdbc:db2:"); // 检查JDBC URL是否以jdbc:db2:开头
  }
}