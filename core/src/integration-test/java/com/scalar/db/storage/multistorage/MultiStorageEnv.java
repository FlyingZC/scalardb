package com.scalar.db.storage.multistorage;

import com.scalar.db.config.DatabaseConfig;
import java.util.Properties;

public final class MultiStorageEnv { // 多存储环境配置工具类，为集成测试提供Cassandra和JDBC存储的配置属性，防止测试间相互干扰

  private static final String PROP_CASSANDRA_CONTACT_POINTS = "scalardb.cassandra.contact_points"; // Cassandra系统属性键：联系点地址，用于从系统属性获取Cassandra服务器的IP地址或主机名
  private static final String PROP_CASSANDRA_CONTACT_PORT = "scalardb.cassandra.contact_port"; // Cassandra系统属性键：联系点端口，用于从系统属性获取Cassandra服务器的端口号
  private static final String PROP_CASSANDRA_USERNAME = "scalardb.cassandra.username"; // Cassandra系统属性键：用户名，用于从系统属性获取连接Cassandra的用户名
  private static final String PROP_CASSANDRA_PASSWORD = "scalardb.cassandra.password"; // Cassandra系统属性键：密码，用于从系统属性获取连接Cassandra的密码

  private static final String PROP_JDBC_CONTACT_POINTS = "scalardb.jdbc.contact_points"; // JDBC系统属性键：联系点地址，用于从系统属性获取JDBC数据库的连接字符串
  private static final String PROP_JDBC_USERNAME = "scalardb.jdbc.username"; // JDBC系统属性键：用户名，用于从系统属性获取连接JDBC数据库的用户名
  private static final String PROP_JDBC_PASSWORD = "scalardb.jdbc.password"; // JDBC系统属性键：密码，用于从系统属性获取连接JDBC数据库的密码

  private static final String DEFAULT_CASSANDRA_CONTACT_POINT = "localhost"; // Cassandra默认联系点地址，当系统属性未设置时使用本地主机
  private static final String DEFAULT_CASSANDRA_USERNAME = "cassandra"; // Cassandra默认用户名，当系统属性未设置时使用cassandra
  private static final String DEFAULT_CASSANDRA_PASSWORD = "cassandra"; // Cassandra默认密码，当系统属性未设置时使用cassandra

  private static final String DEFAULT_JDBC_CONTACT_POINT = "jdbc:postgresql://localhost:5432/"; // JDBC默认连接字符串，指向本地PostgreSQL数据库的5432端口
  private static final String DEFAULT_JDBC_USERNAME = "postgres"; // JDBC默认用户名，当系统属性未设置时使用postgres
  private static final String DEFAULT_JDBC_PASSWORD = "postgres"; // JDBC默认密码，当系统属性未设置时使用postgres

  private MultiStorageEnv() {} // 私有构造函数，防止实例化，该类仅作为工具类提供静态方法

  public static Properties getPropertiesForCassandra(@SuppressWarnings("unused") String testName) { // 获取Cassandra存储的配置属性，根据测试名称生成隔离的系统命名空间，testName参数虽然未使用但保留用于区分不同测试
    String contactPoints =
        System.getProperty(PROP_CASSANDRA_CONTACT_POINTS, DEFAULT_CASSANDRA_CONTACT_POINT); // 从系统属性获取Cassandra联系点地址，若未设置则使用默认值localhost
    String contactPort = System.getProperty(PROP_CASSANDRA_CONTACT_PORT); // 从系统属性获取Cassandra联系点端口，可能为null
    String username = System.getProperty(PROP_CASSANDRA_USERNAME, DEFAULT_CASSANDRA_USERNAME); // 从系统属性获取Cassandra用户名，若未设置则使用默认值cassandra
    String password = System.getProperty(PROP_CASSANDRA_PASSWORD, DEFAULT_CASSANDRA_PASSWORD); // 从系统属性获取Cassandra密码，若未设置则使用默认值cassandra

    Properties properties = new Properties(); // 创建新的Properties对象用于存储配置属性
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, contactPoints); // 设置Cassandra联系点地址到配置属性中
    if (contactPort != null) { // 判断联系点端口是否不为null
      properties.setProperty(DatabaseConfig.CONTACT_PORT, contactPort); // 如果联系点端口不为null，则设置端口号到配置属性中
    }
    properties.setProperty(DatabaseConfig.USERNAME, username); // 设置用户名到配置属性中
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 设置密码到配置属性中
    properties.setProperty(DatabaseConfig.STORAGE, "cassandra"); // 设置存储类型为cassandra
    properties.setProperty(DatabaseConfig.CROSS_PARTITION_SCAN, "true"); // 启用跨分区扫描功能，允许扫描多个分区
    properties.setProperty(DatabaseConfig.CROSS_PARTITION_SCAN_FILTERING, "false"); // 禁用跨分区扫描过滤，Cassandra不支持服务端过滤
    properties.setProperty(DatabaseConfig.CROSS_PARTITION_SCAN_ORDERING, "false"); // 禁用跨分区扫描排序，Cassandra不支持服务端排序

    // Add testName as a metadata schema suffix
    properties.setProperty(
        DatabaseConfig.SYSTEM_NAMESPACE_NAME,
        DatabaseConfig.DEFAULT_SYSTEM_NAMESPACE_NAME + "_" + testName); // 将测试名称追加到默认系统命名空间后，实现测试间的元数据隔离，防止不同测试互相干扰

    // Metadata cache expiration time
    properties.setProperty(DatabaseConfig.METADATA_CACHE_EXPIRATION_TIME_SECS, "1"); // 设置元数据缓存过期时间为1秒，确保测试中能快速感知元数据变化

    return properties; // 返回配置好的Properties对象
  }

  public static Properties getPropertiesForJdbc(String testName) { // 获取JDBC存储的配置属性，根据测试名称生成隔离的系统命名空间，支持PostgreSQL等关系型数据库
    String contactPoints = System.getProperty(PROP_JDBC_CONTACT_POINTS, DEFAULT_JDBC_CONTACT_POINT); // 从系统属性获取JDBC连接字符串，若未设置则使用默认的PostgreSQL连接字符串
    String username = System.getProperty(PROP_JDBC_USERNAME, DEFAULT_JDBC_USERNAME); // 从系统属性获取JDBC用户名，若未设置则使用默认值postgres
    String password = System.getProperty(PROP_JDBC_PASSWORD, DEFAULT_JDBC_PASSWORD); // 从系统属性获取JDBC密码，若未设置则使用默认值postgres

    Properties properties = new Properties(); // 创建新的Properties对象用于存储配置属性
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, contactPoints); // 设置JDBC连接字符串到配置属性中
    properties.setProperty(DatabaseConfig.USERNAME, username); // 设置用户名到配置属性中
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 设置密码到配置属性中
    properties.setProperty(DatabaseConfig.STORAGE, "jdbc"); // 设置存储类型为jdbc
    properties.setProperty(DatabaseConfig.CROSS_PARTITION_SCAN, "true"); // 启用跨分区扫描功能，允许扫描多个分区
    properties.setProperty(DatabaseConfig.CROSS_PARTITION_SCAN_FILTERING, "true"); // 启用跨分区扫描过滤，JDBC数据库支持服务端WHERE条件过滤
    properties.setProperty(DatabaseConfig.CROSS_PARTITION_SCAN_ORDERING, "true"); // 启用跨分区扫描排序，JDBC数据库支持服务端ORDER BY排序

    // Add testName as a metadata schema suffix
    properties.setProperty(
        DatabaseConfig.SYSTEM_NAMESPACE_NAME,
        DatabaseConfig.DEFAULT_SYSTEM_NAMESPACE_NAME + "_" + testName); // 将测试名称追加到默认系统命名空间后，实现测试间的元数据隔离，防止不同测试互相干扰

    // Metadata cache expiration time
    properties.setProperty(DatabaseConfig.METADATA_CACHE_EXPIRATION_TIME_SECS, "1"); // 设置元数据缓存过期时间为1秒，确保测试中能快速感知元数据变化

    return properties; // 返回配置好的Properties对象
  }
}
