package com.scalar.db.storage.jdbc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import com.google.common.collect.ImmutableMap;
import com.scalar.db.config.DatabaseConfig;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.SQLException;
import java.util.Collections;
import java.util.Properties;
import org.apache.commons.dbcp2.BasicDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

public class JdbcUtilsTest { // JdbcUtils工具类的单元测试类，用于测试JDBC数据源初始化、连接池配置以及不同数据库引擎的适配逻辑

  @Mock private RdbEngineStrategy rdbEngine; // 使用Mockito模拟的关系型数据库引擎策略对象，用于测试不同数据库的特定行为

  @BeforeEach
  public void setUp() throws Exception { // 每个测试方法执行前的初始化方法，用于初始化Mock对象
    MockitoAnnotations.openMocks(this).close(); // 初始化并自动关闭Mock注解的字段，确保每个测试都有干净的Mock环境
  }

  @Test
  public void initDataSource_NonTransactional_ShouldReturnProperDataSource() throws SQLException { // 测试非事务模式下初始化数据源是否返回正确配置的BasicDataSource
    // Arrange
    Properties properties = new Properties(); // 创建配置属性对象，用于存储数据库连接参数
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, "jdbc:mysql://localhost:3306/"); // 设置MySQL数据库连接URL
    properties.setProperty(DatabaseConfig.USERNAME, "root"); // 设置数据库用户名
    properties.setProperty(DatabaseConfig.PASSWORD, "mysql"); // 设置数据库密码
    properties.setProperty(DatabaseConfig.STORAGE, "jdbc"); // 设置存储类型为JDBC
    properties.setProperty(JdbcConfig.ISOLATION_LEVEL, "SERIALIZABLE"); // 设置事务隔离级别为SERIALIZABLE（最高隔离级别）
    properties.setProperty(JdbcConfig.CONNECTION_POOL_MIN_IDLE, "10"); // 设置连接池最小空闲连接数为10
    properties.setProperty(JdbcConfig.CONNECTION_POOL_MAX_IDLE, "20"); // 设置连接池最大空闲连接数为20
    properties.setProperty(JdbcConfig.CONNECTION_POOL_MAX_TOTAL, "30"); // 设置连接池最大连接数为30
    properties.setProperty(JdbcConfig.PREPARED_STATEMENTS_POOL_ENABLED, "true"); // 启用预编译语句缓存池
    properties.setProperty(JdbcConfig.PREPARED_STATEMENTS_POOL_MAX_OPEN, "100"); // 设置预编译语句缓存池最大打开数为100

    JdbcConfig config = new JdbcConfig(new DatabaseConfig(properties)); // 使用配置属性创建JdbcConfig配置对象
    Driver driver = new com.mysql.cj.jdbc.Driver(); // 创建MySQL JDBC驱动实例
    when(rdbEngine.getDriver()).thenReturn(driver); // 模拟rdbEngine.getDriver()方法返回MySQL驱动
    when(rdbEngine.getConnectionProperties(config)).thenReturn(Collections.emptyMap()); // 模拟rdbEngine.getConnectionProperties()返回空的连接属性Map

    // Act
    BasicDataSource dataSource = JdbcUtils.initDataSource(config, rdbEngine); // 调用JdbcUtils.initDataSource方法初始化数据源（非事务模式）

    // Assert
    assertThat(dataSource.getDriver()).isEqualTo(driver); // 验证数据源的驱动是否为MySQL驱动
    assertThat(dataSource.getUrl()).isEqualTo("jdbc:mysql://localhost:3306/"); // 验证数据源的URL是否正确
    assertThat(dataSource.getUsername()).isEqualTo("root"); // 验证数据源的用户名是否正确
    assertThat(dataSource.getPassword()).isEqualTo("mysql"); // 验证数据源的密码是否正确

    assertThat(dataSource.getDefaultAutoCommit()).isEqualTo(null); // 验证非事务模式下默认自动提交为null（由DBCP2默认值决定）
    assertThat(dataSource.getAutoCommitOnReturn()).isEqualTo(true); // 验证连接归还到池时自动提交为true（非事务模式）
    assertThat(dataSource.getDefaultTransactionIsolation()) // 验证默认事务隔离级别是否为SERIALIZABLE
        .isEqualTo(Connection.TRANSACTION_SERIALIZABLE);
    assertThat(dataSource.getDefaultReadOnly()).isFalse(); // 验证默认只读模式为false

    assertThat(dataSource.getMinIdle()).isEqualTo(10); // 验证最小空闲连接数为10
    assertThat(dataSource.getMaxIdle()).isEqualTo(20); // 验证最大空闲连接数为20
    assertThat(dataSource.getMaxTotal()).isEqualTo(30); // 验证最大连接数为30
    assertThat(dataSource.isPoolPreparedStatements()).isEqualTo(true); // 验证预编译语句缓存池已启用
    assertThat(dataSource.getMaxOpenPreparedStatements()).isEqualTo(100); // 验证预编译语句缓存池最大打开数为100

    dataSource.close(); // 关闭数据源，释放资源
  }

  @Test
  public void initDataSource_Transactional_ShouldReturnProperDataSource() throws SQLException { // 测试事务模式下初始化数据源是否返回正确配置的BasicDataSource
    // Arrange
    Properties properties = new Properties(); // 创建配置属性对象，用于存储数据库连接参数
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, "jdbc:postgresql://localhost:5432/"); // 设置PostgreSQL数据库连接URL
    properties.setProperty(DatabaseConfig.USERNAME, "user"); // 设置数据库用户名
    properties.setProperty(DatabaseConfig.PASSWORD, "postgres"); // 设置数据库密码
    properties.setProperty(DatabaseConfig.STORAGE, "jdbc"); // 设置存储类型为JDBC
    properties.setProperty(JdbcConfig.ISOLATION_LEVEL, "READ_COMMITTED"); // 设置事务隔离级别为READ_COMMITTED
    properties.setProperty(JdbcConfig.CONNECTION_POOL_MIN_IDLE, "30"); // 设置连接池最小空闲连接数为30
    properties.setProperty(JdbcConfig.CONNECTION_POOL_MAX_IDLE, "40"); // 设置连接池最大空闲连接数为40
    properties.setProperty(JdbcConfig.CONNECTION_POOL_MAX_TOTAL, "50"); // 设置连接池最大连接数为50
    properties.setProperty(JdbcConfig.PREPARED_STATEMENTS_POOL_ENABLED, "true"); // 启用预编译语句缓存池
    properties.setProperty(JdbcConfig.PREPARED_STATEMENTS_POOL_MAX_OPEN, "200"); // 设置预编译语句缓存池最大打开数为200

    JdbcConfig config = new JdbcConfig(new DatabaseConfig(properties)); // 使用配置属性创建JdbcConfig配置对象
    Driver driver = new org.postgresql.Driver(); // 创建PostgreSQL JDBC驱动实例
    when(rdbEngine.getDriver()).thenReturn(driver); // 模拟rdbEngine.getDriver()方法返回PostgreSQL驱动
    when(rdbEngine.getConnectionProperties(config)).thenReturn(Collections.emptyMap()); // 模拟rdbEngine.getConnectionProperties()返回空的连接属性Map

    // Act
    BasicDataSource dataSource = JdbcUtils.initDataSource(config, rdbEngine, true); // 调用JdbcUtils.initDataSource方法初始化数据源（事务模式，第三个参数为true）

    // Assert
    assertThat(dataSource.getDriver()).isEqualTo(driver); // 验证数据源的驱动是否为PostgreSQL驱动
    assertThat(dataSource.getUrl()).isEqualTo("jdbc:postgresql://localhost:5432/"); // 验证数据源的URL是否正确
    assertThat(dataSource.getUsername()).isEqualTo("user"); // 验证数据源的用户名是否正确
    assertThat(dataSource.getPassword()).isEqualTo("postgres"); // 验证数据源的密码是否正确

    assertThat(dataSource.getDefaultAutoCommit()).isEqualTo(false); // 验证事务模式下默认自动提交为false（需要手动提交）
    assertThat(dataSource.getAutoCommitOnReturn()).isEqualTo(false); // 验证连接归还到池时自动提交为false（事务模式）
    assertThat(dataSource.getDefaultTransactionIsolation()) // 验证默认事务隔离级别是否为READ_COMMITTED
        .isEqualTo(Connection.TRANSACTION_READ_COMMITTED);
    assertThat(dataSource.getDefaultReadOnly()).isFalse(); // 验证默认只读模式为false

    assertThat(dataSource.getMinIdle()).isEqualTo(30); // 验证最小空闲连接数为30
    assertThat(dataSource.getMaxIdle()).isEqualTo(40); // 验证最大空闲连接数为40
    assertThat(dataSource.getMaxTotal()).isEqualTo(50); // 验证最大连接数为50
    assertThat(dataSource.isPoolPreparedStatements()).isEqualTo(true); // 验证预编译语句缓存池已启用
    assertThat(dataSource.getMaxOpenPreparedStatements()).isEqualTo(200); // 验证预编译语句缓存池最大打开数为200

    dataSource.close(); // 关闭数据源，释放资源
  }

  @Test
  public void initDataSource_WithRdbEngineConnectionProperties_ShouldAddProperties() { // 测试初始化数据源时，是否正确添加RdbEngine特定的连接属性
    // Arrange
    Properties properties = new Properties(); // 创建配置属性对象，用于存储数据库连接参数
    properties.setProperty( // 设置SQL Server数据库连接URL，包含prop1和prop3属性
        DatabaseConfig.CONTACT_POINTS,
        "jdbc:sqlserver://localhost:5432;prop1=prop1Value;prop3=prop3Value");
    properties.setProperty(DatabaseConfig.USERNAME, "foo"); // 设置数据库用户名
    properties.setProperty(DatabaseConfig.PASSWORD, "pass"); // 设置数据库密码
    properties.setProperty(DatabaseConfig.STORAGE, "jdbc"); // 设置存储类型为JDBC

    JdbcConfig config = new JdbcConfig(new DatabaseConfig(properties)); // 使用配置属性创建JdbcConfig配置对象
    Driver driver = new com.microsoft.sqlserver.jdbc.SQLServerDriver(); // 创建SQL Server JDBC驱动实例
    when(rdbEngine.getDriver()).thenReturn(driver); // 模拟rdbEngine.getDriver()方法返回SQL Server驱动
    when(rdbEngine.getConnectionProperties(config)) // 模拟rdbEngine.getConnectionProperties()返回包含prop1和prop2的不可变Map
        .thenReturn(ImmutableMap.of("prop1", "prop1Value", "prop2", "prop2Value"));

    try (MockedStatic<JdbcUtils> jdbcUtils = // 创建JdbcUtils的静态Mock对象，使用try-with-resources确保自动关闭
        Mockito.mockStatic( // 使用Mockito创建静态Mock
            JdbcUtils.class, withSettings().defaultAnswer(Answers.CALLS_REAL_METHODS))) { // 设置默认答案为调用真实方法
      BasicDataSource dataSource = spy(BasicDataSource.class); // 创建BasicDataSource的Spy对象，用于验证方法调用
      jdbcUtils.when(JdbcUtils::createDataSource).thenReturn(dataSource); // 模拟JdbcUtils.createDataSource()方法返回Spy的dataSource

      // Act
      jdbcUtils.when(() -> JdbcUtils.initDataSource(config, rdbEngine)).thenCallRealMethod(); // 调用真实的initDataSource方法

      // Assert
      verify(dataSource).addConnectionProperty("prop1", "prop1Value"); // 验证是否调用了addConnectionProperty添加prop1属性
      verify(dataSource).addConnectionProperty("prop2", "prop2Value"); // 验证是否调用了addConnectionProperty添加prop2属性
      verify(dataSource, never()).setConnectionProperties(anyString()); // 验证没有调用setConnectionProperties方法（使用addConnectionProperty替代）
    }
  }

  @Test
  public void initDataSourceForTableMetadata_ShouldReturnProperDataSource() throws SQLException { // 测试为表元数据查询初始化数据源是否返回正确配置的BasicDataSource
    // Arrange
    Properties properties = new Properties(); // 创建配置属性对象，用于存储数据库连接参数
    properties.setProperty( // 设置Oracle数据库连接URL
        DatabaseConfig.CONTACT_POINTS, "jdbc:oracle:thin:@localhost:1521/XEPDB1");
    properties.setProperty(DatabaseConfig.USERNAME, "user"); // 设置数据库用户名
    properties.setProperty(DatabaseConfig.PASSWORD, "oracle"); // 设置数据库密码
    properties.setProperty(DatabaseConfig.STORAGE, "jdbc"); // 设置存储类型为JDBC
    properties.setProperty(JdbcConfig.ISOLATION_LEVEL, "REPEATABLE_READ"); // 设置事务隔离级别为REPEATABLE_READ
    properties.setProperty(JdbcConfig.TABLE_METADATA_CONNECTION_POOL_MIN_IDLE, "100"); // 设置表元数据连接池最小空闲连接数为100
    properties.setProperty(JdbcConfig.TABLE_METADATA_CONNECTION_POOL_MAX_IDLE, "200"); // 设置表元数据连接池最大空闲连接数为200
    properties.setProperty(JdbcConfig.TABLE_METADATA_CONNECTION_POOL_MAX_TOTAL, "300"); // 设置表元数据连接池最大连接数为300

    JdbcConfig config = new JdbcConfig(new DatabaseConfig(properties)); // 使用配置属性创建JdbcConfig配置对象
    Driver driver = new oracle.jdbc.driver.OracleDriver(); // 创建Oracle JDBC驱动实例
    when(rdbEngine.getDriver()).thenReturn(driver); // 模拟rdbEngine.getDriver()方法返回Oracle驱动

    // Act
    BasicDataSource tableMetadataDataSource = // 调用JdbcUtils.initDataSourceForTableMetadata方法初始化表元数据数据源
        JdbcUtils.initDataSourceForTableMetadata(config, rdbEngine);

    // Assert
    assertThat(tableMetadataDataSource.getDriver()).isEqualTo(driver); // 验证数据源的驱动是否为Oracle驱动
    assertThat(tableMetadataDataSource.getUrl()) // 验证数据源的URL是否正确
        .isEqualTo("jdbc:oracle:thin:@localhost:1521/XEPDB1");
    assertThat(tableMetadataDataSource.getUsername()).isEqualTo("user"); // 验证数据源的用户名是否正确
    assertThat(tableMetadataDataSource.getPassword()).isEqualTo("oracle"); // 验证数据源的密码是否正确

    assertThat(tableMetadataDataSource.getDefaultTransactionIsolation()) // 验证默认事务隔离级别是否为REPEATABLE_READ
        .isEqualTo(Connection.TRANSACTION_REPEATABLE_READ);
    assertThat(tableMetadataDataSource.getDefaultReadOnly()).isFalse(); // 验证默认只读模式为false

    assertThat(tableMetadataDataSource.getMinIdle()).isEqualTo(100); // 验证最小空闲连接数为100
    assertThat(tableMetadataDataSource.getMaxIdle()).isEqualTo(200); // 验证最大空闲连接数为200
    assertThat(tableMetadataDataSource.getMaxTotal()).isEqualTo(300); // 验证最大连接数为300

    tableMetadataDataSource.close(); // 关闭数据源，释放资源
  }

  @Test
  public void initDataSourceForAdmin_ShouldReturnProperDataSource() throws SQLException { // 测试为管理操作初始化数据源是否返回正确配置的BasicDataSource
    // Arrange
    Properties properties = new Properties(); // 创建配置属性对象，用于存储数据库连接参数
    properties.setProperty(DatabaseConfig.CONTACT_POINTS, "jdbc:sqlserver://localhost:1433"); // 设置SQL Server数据库连接URL
    properties.setProperty(DatabaseConfig.USERNAME, "user"); // 设置数据库用户名
    properties.setProperty(DatabaseConfig.PASSWORD, "sqlserver"); // 设置数据库密码
    properties.setProperty(DatabaseConfig.STORAGE, "jdbc"); // 设置存储类型为JDBC
    properties.setProperty(JdbcConfig.ISOLATION_LEVEL, "READ_UNCOMMITTED"); // 设置事务隔离级别为READ_UNCOMMITTED
    properties.setProperty(JdbcConfig.ADMIN_CONNECTION_POOL_MIN_IDLE, "100"); // 设置管理操作连接池最小空闲连接数为100
    properties.setProperty(JdbcConfig.ADMIN_CONNECTION_POOL_MAX_IDLE, "200"); // 设置管理操作连接池最大空闲连接数为200
    properties.setProperty(JdbcConfig.ADMIN_CONNECTION_POOL_MAX_TOTAL, "300"); // 设置管理操作连接池最大连接数为300

    JdbcConfig config = new JdbcConfig(new DatabaseConfig(properties)); // 使用配置属性创建JdbcConfig配置对象
    Driver driver = new com.microsoft.sqlserver.jdbc.SQLServerDriver(); // 创建SQL Server JDBC驱动实例
    when(rdbEngine.getDriver()).thenReturn(driver); // 模拟rdbEngine.getDriver()方法返回SQL Server驱动

    // Act
    BasicDataSource adminDataSource = JdbcUtils.initDataSourceForAdmin(config, rdbEngine); // 调用JdbcUtils.initDataSourceForAdmin方法初始化管理操作数据源

    // Assert
    assertThat(adminDataSource.getDriver()).isEqualTo(driver); // 验证数据源的驱动是否为SQL Server驱动
    assertThat(adminDataSource.getUrl()).isEqualTo("jdbc:sqlserver://localhost:1433"); // 验证数据源的URL是否正确
    assertThat(adminDataSource.getUsername()).isEqualTo("user"); // 验证数据源的用户名是否正确
    assertThat(adminDataSource.getPassword()).isEqualTo("sqlserver"); // 验证数据源的密码是否正确

    assertThat(adminDataSource.getDefaultTransactionIsolation()) // 验证默认事务隔离级别是否为READ_UNCOMMITTED
        .isEqualTo(Connection.TRANSACTION_READ_UNCOMMITTED);
    assertThat(adminDataSource.getDefaultReadOnly()).isFalse(); // 验证默认只读模式为false

    assertThat(adminDataSource.getMinIdle()).isEqualTo(100); // 验证最小空闲连接数为100
    assertThat(adminDataSource.getMaxIdle()).isEqualTo(200); // 验证最大空闲连接数为200
    assertThat(adminDataSource.getMaxTotal()).isEqualTo(300); // 验证最大连接数为300

    adminDataSource.close(); // 关闭数据源，释放资源
  }
}
