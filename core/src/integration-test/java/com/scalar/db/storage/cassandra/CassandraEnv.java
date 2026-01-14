package com.scalar.db.storage.cassandra;

import com.scalar.db.config.DatabaseConfig;
import java.util.Properties;

public final class CassandraEnv { // Cassandra环境配置工具类，用于集成测试中提供Cassandra数据库连接配置，采用工具类设计模式，提供静态方法生成配置属性
  private static final String PROP_CASSANDRA_CONTACT_POINTS = "scalardb.cassandra.contact_points"; // 系统属性键名，用于从系统属性中获取Cassandra连接点地址
  private static final String PROP_CASSANDRA_USERNAME = "scalardb.cassandra.username"; // 系统属性键名，用于从系统属性中获取Cassandra管理员用户名
  private static final String PROP_CASSANDRA_PASSWORD = "scalardb.cassandra.password"; // 系统属性键名，用于从系统属性中获取Cassandra管理员密码
  private static final String PROP_CASSANDRA_NORMAL_USERNAME = "scalardb.cassandra.normal_username"; // 系统属性键名，用于从系统属性中获取Cassandra普通用户名
  private static final String PROP_CASSANDRA_NORMAL_PASSWORD = "scalardb.cassandra.normal_password"; // 系统属性键名，用于从系统属性中获取Cassandra普通用户密码

  private static final String DEFAULT_CASSANDRA_CONTACT_POINTS = "localhost"; // 默认Cassandra连接点地址，当系统属性未设置时使用
  private static final String DEFAULT_CASSANDRA_USERNAME = "cassandra"; // 默认Cassandra管理员用户名，当系统属性未设置时使用
  private static final String DEFAULT_CASSANDRA_PASSWORD = "cassandra"; // 默认Cassandra管理员密码，当系统属性未设置时使用
  private static final String DEFAULT_CASSANDRA_NORMAL_USERNAME = "test"; // 默认Cassandra普通用户名，当系统属性未设置时使用
  private static final String DEFAULT_CASSANDRA_NORMAL_PASSWORD = "test"; // 默认Cassandra普通用户密码，当系统属性未设置时使用

  private CassandraEnv() {} // 私有构造函数，防止实例化，强制使用静态方法

  public static Properties getProperties(String testName) { // 获取管理员权限的数据库配置属性，参数testName用于生成唯一的系统命名空间后缀，返回完整的Properties配置对象
    String contactPoints =
        System.getProperty(PROP_CASSANDRA_CONTACT_POINTS, DEFAULT_CASSANDRA_CONTACT_POINTS); // 从系统属性获取Cassandra连接点，如果未设置则使用默认值localhost
    String username = System.getProperty(PROP_CASSANDRA_USERNAME, DEFAULT_CASSANDRA_USERNAME); // 从系统属性获取Cassandra管理员用户名，如果未设置则使用默认值cassandra
    String password = System.getProperty(PROP_CASSANDRA_PASSWORD, DEFAULT_CASSANDRA_PASSWORD); // 从系统属性获取Cassandra管理员密码，如果未设置则使用默认值cassandra

    Properties properties = new Properties(); // 创建Properties对象用于存储数据库配置
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, contactPoints); // 设置Cassandra连接点地址到配置中
    properties.setProperty(DatabaseConfig.USERNAME, username); // 设置管理员用户名到配置中
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 设置管理员密码到配置中
    properties.setProperty(DatabaseConfig.CROSS_PARTITION_SCAN, "true"); // 启用跨分区扫描功能，允许扫描跨越多个Cassandra分区的数据
    properties.setProperty(DatabaseConfig.CROSS_PARTITION_SCAN_FILTERING, "true"); // 启用跨分区扫描过滤，在服务器端进行过滤以提高性能
    properties.setProperty(DatabaseConfig.CROSS_PARTITION_SCAN_ORDERING, "false"); // 禁用跨分区扫描排序，因为跨分区排序性能开销大

    // Add testName as a metadata schema suffix
    properties.setProperty(
        DatabaseConfig.SYSTEM_NAMESPACE_NAME,
        DatabaseConfig.DEFAULT_SYSTEM_NAMESPACE_NAME + "_" + testName); // 设置系统命名空间名称，使用testName作为后缀以隔离不同测试的元数据

    // Metadata cache expiration time
    properties.setProperty(DatabaseConfig.METADATA_CACHE_EXPIRATION_TIME_SECS, "1"); // 设置元数据缓存过期时间为1秒，确保测试期间元数据能够及时更新

    return properties; // 返回配置好的Properties对象
  }

  public static Properties getPropertiesForNormalUser(String testName) { // 获取普通用户权限的数据库配置属性，参数testName用于生成唯一的系统命名空间后缀，返回普通用户的Properties配置对象
    Properties properties = getProperties(testName); // 调用getProperties方法获取基础配置，包含连接点和系统命名空间等通用设置

    String username =
        System.getProperty(PROP_CASSANDRA_NORMAL_USERNAME, DEFAULT_CASSANDRA_NORMAL_USERNAME); // 从系统属性获取Cassandra普通用户名，如果未设置则使用默认值test
    String password =
        System.getProperty(PROP_CASSANDRA_NORMAL_PASSWORD, DEFAULT_CASSANDRA_NORMAL_PASSWORD); // 从系统属性获取Cassandra普通用户密码，如果未设置则使用默认值test
    properties.setProperty(DatabaseConfig.USERNAME, username); // 覆盖配置中的用户名为普通用户名
    properties.setProperty(DatabaseConfig.PASSWORD, password); // 覆盖配置中的密码为普通用户密码

    return properties; // 返回配置好的普通用户Properties对象
  }
}
