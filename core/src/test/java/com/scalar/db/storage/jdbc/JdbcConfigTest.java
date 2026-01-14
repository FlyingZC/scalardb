package com.scalar.db.storage.jdbc; // JDBC存储模块的包声明

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ的静态断言方法，用于测试验证
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ的异常断言方法，用于验证异常抛出

import com.scalar.db.config.DatabaseConfig; // 导入ScalarDB的数据库配置类，用于封装数据库连接配置
import java.time.LocalDate; // 导入Java日期类，用于处理日期类型配置
import java.time.format.DateTimeFormatter; // 导入日期格式化类，用于解析日期字符串
import java.util.Properties; // 导入Java属性类，用于存储配置键值对
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法

public class JdbcConfigTest { // JdbcConfig配置类的单元测试类，用于验证JDBC配置的加载、解析和默认值处理逻辑

  private static final String ANY_JDBC_URL = "jdbc:mysql://localhost:3306/"; // 测试用的任意JDBC连接URL常量，指向本地MySQL数据库
  private static final String ANY_USERNAME = "root"; // 测试用的任意数据库用户名常量
  private static final String ANY_PASSWORD = "mysql"; // 测试用的任意数据库密码常量
  private static final String JDBC_STORAGE = "jdbc"; // JDBC存储类型的常量标识符
  private static final String ANY_METADATA_SCHEMA = "any_schema"; // 测试用的任意元数据模式名称常量

  @Test
  public void constructor_AllPropertiesGiven_ShouldLoadProperly() { // 测试方法：验证当提供所有属性时，JdbcConfig构造函数能够正确加载所有配置项
    // Arrange
    Properties props = new Properties(); // 创建Properties对象用于存储测试配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_JDBC_URL); // 设置JDBC连接URL配置项
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置数据库用户名配置项
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置数据库密码配置项
    props.setProperty(DatabaseConfig.STORAGE, JDBC_STORAGE); // 设置存储类型为jdbc
    props.setProperty(DatabaseConfig.SYSTEM_NAMESPACE_NAME, ANY_METADATA_SCHEMA); // 设置系统命名空间名称
    props.setProperty(JdbcConfig.CONNECTION_POOL_MIN_IDLE, "1"); // 设置连接池最小空闲连接数为1
    props.setProperty(JdbcConfig.CONNECTION_POOL_MAX_IDLE, "100"); // 设置连接池最大空闲连接数为100
    props.setProperty(JdbcConfig.CONNECTION_POOL_MAX_TOTAL, "500"); // 设置连接池最大总连接数为500
    props.setProperty(JdbcConfig.PREPARED_STATEMENTS_POOL_ENABLED, "true"); // 启用预编译语句池
    props.setProperty(JdbcConfig.PREPARED_STATEMENTS_POOL_MAX_OPEN, "300"); // 设置预编译语句池最大打开数量为300
    props.setProperty(JdbcConfig.ISOLATION_LEVEL, Isolation.SERIALIZABLE.name()); // 设置事务隔离级别为SERIALIZABLE
    props.setProperty(JdbcConfig.TABLE_METADATA_CONNECTION_POOL_MIN_IDLE, "100"); // 设置表元数据连接池最小空闲连接数为100
    props.setProperty(JdbcConfig.TABLE_METADATA_CONNECTION_POOL_MAX_IDLE, "200"); // 设置表元数据连接池最大空闲连接数为200
    props.setProperty(JdbcConfig.TABLE_METADATA_CONNECTION_POOL_MAX_TOTAL, "300"); // 设置表元数据连接池最大总连接数为300
    props.setProperty(JdbcConfig.ADMIN_CONNECTION_POOL_MIN_IDLE, "50"); // 设置管理操作连接池最小空闲连接数为50
    props.setProperty(JdbcConfig.ADMIN_CONNECTION_POOL_MAX_IDLE, "150"); // 设置管理操作连接池最大空闲连接数为150
    props.setProperty(JdbcConfig.ADMIN_CONNECTION_POOL_MAX_TOTAL, "200"); // 设置管理操作连接池最大总连接数为200
    props.setProperty(JdbcConfig.MYSQL_VARIABLE_KEY_COLUMN_SIZE, "64"); // 设置MySQL可变键列大小为64字节
    props.setProperty(JdbcConfig.ORACLE_VARIABLE_KEY_COLUMN_SIZE, "64"); // 设置Oracle可变键列大小为64字节
    props.setProperty(JdbcConfig.DB2_VARIABLE_KEY_COLUMN_SIZE, "64"); // 设置DB2可变键列大小为64字节
    props.setProperty(JdbcConfig.ORACLE_TIME_COLUMN_DEFAULT_DATE_COMPONENT, "2020-01-01"); // 设置Oracle时间列默认日期组件为2020-01-01
    props.setProperty(JdbcConfig.DB2_TIME_COLUMN_DEFAULT_DATE_COMPONENT, "2022-01-01"); // 设置DB2时间列默认日期组件为2022-01-01

    // Act
    JdbcConfig config = new JdbcConfig(new DatabaseConfig(props)); // 使用配置属性创建DatabaseConfig对象，然后创建JdbcConfig实例

    // Assert
    assertThat(config.getJdbcUrl()).isEqualTo(ANY_JDBC_URL); // 验证JDBC URL是否正确加载
    assertThat(config.getUsername().isPresent()).isTrue(); // 验证用户名是否存在
    assertThat(config.getUsername().get()).isEqualTo(ANY_USERNAME); // 验证用户名值是否正确
    assertThat(config.getPassword().isPresent()).isTrue(); // 验证密码是否存在
    assertThat(config.getPassword().get()).isEqualTo(ANY_PASSWORD); // 验证密码值是否正确
    assertThat(config.getConnectionPoolMinIdle()).isEqualTo(1); // 验证连接池最小空闲连接数是否为1
    assertThat(config.getConnectionPoolMaxIdle()).isEqualTo(100); // 验证连接池最大空闲连接数是否为100
    assertThat(config.getConnectionPoolMaxTotal()).isEqualTo(500); // 验证连接池最大总连接数是否为500
    assertThat(config.isPreparedStatementsPoolEnabled()).isEqualTo(true); // 验证预编译语句池是否启用
    assertThat(config.getPreparedStatementsPoolMaxOpen()).isEqualTo(300); // 验证预编译语句池最大打开数量是否为300
    assertThat(config.getIsolation()).isPresent(); // 验证隔离级别是否设置
    assertThat(config.getIsolation().get()).isEqualTo(Isolation.SERIALIZABLE); // 验证隔离级别是否为SERIALIZABLE
    assertThat(config.getMetadataSchema()).isEqualTo(ANY_METADATA_SCHEMA); // 验证元数据模式名称是否正确
    assertThat(config.getTableMetadataConnectionPoolMinIdle()).isEqualTo(100); // 验证表元数据连接池最小空闲连接数是否为100
    assertThat(config.getTableMetadataConnectionPoolMaxIdle()).isEqualTo(200); // 验证表元数据连接池最大空闲连接数是否为200
    assertThat(config.getTableMetadataConnectionPoolMaxTotal()).isEqualTo(300); // 验证表元数据连接池最大总连接数是否为300
    assertThat(config.getAdminConnectionPoolMinIdle()).isEqualTo(50); // 验证管理操作连接池最小空闲连接数是否为50
    assertThat(config.getAdminConnectionPoolMaxIdle()).isEqualTo(150); // 验证管理操作连接池最大空闲连接数是否为150
    assertThat(config.getAdminConnectionPoolMaxTotal()).isEqualTo(200); // 验证管理操作连接池最大总连接数是否为200
    assertThat(config.getMysqlVariableKeyColumnSize()).isEqualTo(64); // 验证MySQL可变键列大小是否为64
    assertThat(config.getOracleVariableKeyColumnSize()).isEqualTo(64); // 验证Oracle可变键列大小是否为64
    assertThat(config.getDb2VariableKeyColumnSize()).isEqualTo(64); // 验证DB2可变键列大小是否为64
    assertThat(config.getOracleTimeColumnDefaultDateComponent()) // 验证Oracle时间列默认日期组件是否正确
        .isEqualTo(LocalDate.parse("2020-01-01", DateTimeFormatter.ISO_LOCAL_DATE)); // 解析并验证日期值为2020-01-01
    assertThat(config.getDb2TimeColumnDefaultDateComponent()) // 验证DB2时间列默认日期组件是否正确
        .isEqualTo(LocalDate.parse("2022-01-01", DateTimeFormatter.ISO_LOCAL_DATE)); // 解析并验证日期值为2022-01-01
  }

  @Test
  public void
      constructor_PropertiesWithoutConnectionPoolPropertiesGiven_ShouldLoadProperlyAndUseDefaultValues() { // 测试方法：验证当未提供连接池属性时，JdbcConfig应正确加载并使用默认值
    // Arrange
    Properties props = new Properties(); // 创建Properties对象用于存储测试配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_JDBC_URL); // 设置JDBC连接URL配置项
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置数据库用户名配置项
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置数据库密码配置项
    props.setProperty(DatabaseConfig.STORAGE, JDBC_STORAGE); // 设置存储类型为jdbc

    // Act
    JdbcConfig config = new JdbcConfig(new DatabaseConfig(props)); // 使用配置属性创建DatabaseConfig对象，然后创建JdbcConfig实例

    // Assert
    assertThat(config.getJdbcUrl()).isEqualTo(ANY_JDBC_URL); // 验证JDBC URL是否正确加载
    assertThat(config.getUsername().isPresent()).isTrue(); // 验证用户名是否存在
    assertThat(config.getUsername().get()).isEqualTo(ANY_USERNAME); // 验证用户名值是否正确
    assertThat(config.getPassword().isPresent()).isTrue(); // 验证密码是否存在
    assertThat(config.getPassword().get()).isEqualTo(ANY_PASSWORD); // 验证密码值是否正确
    assertThat(config.getConnectionPoolMinIdle()) // 验证连接池最小空闲连接数是否使用默认值
        .isEqualTo(JdbcConfig.DEFAULT_CONNECTION_POOL_MIN_IDLE); // 与默认最小空闲连接数比较
    assertThat(config.getConnectionPoolMaxIdle()) // 验证连接池最大空闲连接数是否使用默认值
        .isEqualTo(JdbcConfig.DEFAULT_CONNECTION_POOL_MAX_IDLE); // 与默认最大空闲连接数比较
    assertThat(config.getConnectionPoolMaxTotal()) // 验证连接池最大总连接数是否使用默认值
        .isEqualTo(JdbcConfig.DEFAULT_CONNECTION_POOL_MAX_TOTAL); // 与默认最大总连接数比较
    assertThat(config.isPreparedStatementsPoolEnabled()) // 验证预编译语句池是否启用是否使用默认值
        .isEqualTo(JdbcConfig.DEFAULT_PREPARED_STATEMENTS_POOL_ENABLED); // 与默认启用状态比较
    assertThat(config.getPreparedStatementsPoolMaxOpen()) // 验证预编译语句池最大打开数量是否使用默认值
        .isEqualTo(JdbcConfig.DEFAULT_PREPARED_STATEMENTS_POOL_MAX_OPEN); // 与默认最大打开数量比较
    assertThat(config.getIsolation()).isNotPresent(); // 验证隔离级别是否未设置（使用默认值）
    assertThat(config.getMetadataSchema()).isEqualTo(DatabaseConfig.DEFAULT_SYSTEM_NAMESPACE_NAME); // 验证元数据模式是否使用默认系统命名空间名称
    assertThat(config.getTableMetadataConnectionPoolMinIdle()) // 验证表元数据连接池最小空闲连接数是否使用默认值
        .isEqualTo(JdbcConfig.DEFAULT_TABLE_METADATA_CONNECTION_POOL_MIN_IDLE); // 与默认最小空闲连接数比较
    assertThat(config.getTableMetadataConnectionPoolMaxIdle()) // 验证表元数据连接池最大空闲连接数是否使用默认值
        .isEqualTo(JdbcConfig.DEFAULT_TABLE_METADATA_CONNECTION_POOL_MAX_IDLE); // 与默认最大空闲连接数比较
    assertThat(config.getTableMetadataConnectionPoolMaxTotal()) // 验证表元数据连接池最大总连接数是否使用默认值
        .isEqualTo(JdbcConfig.DEFAULT_TABLE_METADATA_CONNECTION_POOL_MAX_TOTAL); // 与默认最大总连接数比较
    assertThat(config.getMysqlVariableKeyColumnSize()) // 验证MySQL可变键列大小是否使用默认值
        .isEqualTo(JdbcConfig.DEFAULT_VARIABLE_KEY_COLUMN_SIZE); // 与默认键列大小比较
    assertThat(config.getOracleVariableKeyColumnSize()) // 验证Oracle可变键列大小是否使用默认值
        .isEqualTo(JdbcConfig.DEFAULT_VARIABLE_KEY_COLUMN_SIZE); // 与默认键列大小比较
    assertThat(config.getDb2VariableKeyColumnSize()) // 验证DB2可变键列大小是否使用默认值
        .isEqualTo(JdbcConfig.DEFAULT_VARIABLE_KEY_COLUMN_SIZE); // 与默认键列大小比较
    assertThat(config.getOracleTimeColumnDefaultDateComponent()) // 验证Oracle时间列默认日期组件是否使用默认值
        .isEqualTo(JdbcConfig.DEFAULT_ORACLE_TIME_COLUMN_DEFAULT_DATE_COMPONENT); // 与默认日期组件比较
    assertThat(config.getDb2TimeColumnDefaultDateComponent()) // 验证DB2时间列默认日期组件是否使用默认值
        .isEqualTo(JdbcConfig.DEFAULT_DB2_TIME_COLUMN_DEFAULT_DATE_COMPONENT); // 与默认日期组件比较
  }

  @Test
  public void constructor_PropertiesWithWrongStorage_ShouldThrowIllegalArgumentException() { // 测试方法：验证当存储类型错误时，构造函数应抛出IllegalArgumentException异常
    // Arrange
    Properties props = new Properties(); // 创建Properties对象用于存储测试配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_JDBC_URL); // 设置JDBC连接URL配置项
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置数据库用户名配置项
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置数据库密码配置项
    props.setProperty(DatabaseConfig.STORAGE, "aaa"); // 设置错误的存储类型为"aaa"

    // Act Assert
    assertThatThrownBy(() -> new JdbcConfig(new DatabaseConfig(props))) // 验证创建JdbcConfig实例时是否抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型是否为IllegalArgumentException
  }

  @Test
  public void
      constructor_PropertiesWithInvalidConnectionPoolPropertiesGiven_ShouldThrowIllegalArgumentException() { // 测试方法：验证当连接池属性无效时，构造函数应抛出IllegalArgumentException异常
    // Arrange
    Properties props = new Properties(); // 创建Properties对象用于存储测试配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_JDBC_URL); // 设置JDBC连接URL配置项
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置数据库用户名配置项
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置数据库密码配置项
    props.setProperty(DatabaseConfig.STORAGE, JDBC_STORAGE); // 设置存储类型为jdbc
    props.setProperty(JdbcConfig.CONNECTION_POOL_MIN_IDLE, "aaa"); // 设置无效的最小空闲连接数为非数字字符串"aaa"
    props.setProperty(JdbcConfig.CONNECTION_POOL_MAX_IDLE, "bbb"); // 设置无效的最大空闲连接数为非数字字符串"bbb"
    props.setProperty(JdbcConfig.CONNECTION_POOL_MAX_TOTAL, "ccc"); // 设置无效的最大总连接数为非数字字符串"ccc"
    props.setProperty(JdbcConfig.PREPARED_STATEMENTS_POOL_ENABLED, "ddd"); // 设置无效的预编译语句池启用状态为非布尔字符串"ddd"
    props.setProperty(JdbcConfig.PREPARED_STATEMENTS_POOL_MAX_OPEN, "eee"); // 设置无效的预编译语句池最大打开数量为非数字字符串"eee"

    // Act Assert
    assertThatThrownBy(() -> new JdbcConfig(new DatabaseConfig(props))) // 验证创建JdbcConfig实例时是否抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型是否为IllegalArgumentException
  }

  @Test
  public void
      constructor_PropertiesWithInvalidPreparedStatementsPoolPropertiesGiven_ShouldThrowIllegalArgumentException() { // 测试方法：验证当预编译语句池属性无效时，构造函数应抛出IllegalArgumentException异常
    // Arrange
    Properties props = new Properties(); // 创建Properties对象用于存储测试配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_JDBC_URL); // 设置JDBC连接URL配置项
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置数据库用户名配置项
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置数据库密码配置项
    props.setProperty(DatabaseConfig.STORAGE, JDBC_STORAGE); // 设置存储类型为jdbc
    props.setProperty(JdbcConfig.PREPARED_STATEMENTS_POOL_ENABLED, "ddd"); // 设置无效的预编译语句池启用状态为非布尔字符串"ddd"
    props.setProperty(JdbcConfig.PREPARED_STATEMENTS_POOL_MAX_OPEN, "eee"); // 设置无效的预编译语句池最大打开数量为非数字字符串"eee"

    // Act Assert
    assertThatThrownBy(() -> new JdbcConfig(new DatabaseConfig(props))) // 验证创建JdbcConfig实例时是否抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型是否为IllegalArgumentException
  }

  @Test
  public void
      constructor_PropertiesWithInvalidIsolationLevelGiven_ShouldThrowIllegalArgumentException() { // 测试方法：验证当隔离级别无效时，构造函数应抛出IllegalArgumentException异常
    // Arrange
    Properties props = new Properties(); // 创建Properties对象用于存储测试配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_JDBC_URL); // 设置JDBC连接URL配置项
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置数据库用户名配置项
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置数据库密码配置项
    props.setProperty(DatabaseConfig.STORAGE, JDBC_STORAGE); // 设置存储类型为jdbc
    props.setProperty(JdbcConfig.ISOLATION_LEVEL, "aaa"); // 设置无效的隔离级别为"aaa"

    // Act Assert
    assertThatThrownBy(() -> new JdbcConfig(new DatabaseConfig(props))) // 验证创建JdbcConfig实例时是否抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型是否为IllegalArgumentException
  }

  @Test
  public void
      constructor_PropertiesWithInvalidTableMetadataConnectionPoolPropertiesGiven_ShouldThrowIllegalArgumentException() { // 测试方法：验证当表元数据连接池属性无效时，构造函数应抛出IllegalArgumentException异常
    // Arrange
    Properties props = new Properties(); // 创建Properties对象用于存储测试配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_JDBC_URL); // 设置JDBC连接URL配置项
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置数据库用户名配置项
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置数据库密码配置项
    props.setProperty(DatabaseConfig.STORAGE, JDBC_STORAGE); // 设置存储类型为jdbc
    props.setProperty(JdbcConfig.TABLE_METADATA_CONNECTION_POOL_MIN_IDLE, "aaa"); // 设置无效的表元数据连接池最小空闲连接数为非数字字符串"aaa"
    props.setProperty(JdbcConfig.TABLE_METADATA_CONNECTION_POOL_MAX_IDLE, "bbb"); // 设置无效的表元数据连接池最大空闲连接数为非数字字符串"bbb"
    props.setProperty(JdbcConfig.TABLE_METADATA_CONNECTION_POOL_MAX_TOTAL, "ccc"); // 设置无效的表元数据连接池最大总连接数为非数字字符串"ccc"

    // Act Assert
    assertThatThrownBy(() -> new JdbcConfig(new DatabaseConfig(props))) // 验证创建JdbcConfig实例时是否抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型是否为IllegalArgumentException
  }

  @Test
  public void
      constructor_PropertiesWithInvalidAdminConnectionPoolPropertiesGiven_ShouldThrowIllegalArgumentException() { // 测试方法：验证当管理操作连接池属性无效时，构造函数应抛出IllegalArgumentException异常
    // Arrange
    Properties props = new Properties(); // 创建Properties对象用于存储测试配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_JDBC_URL); // 设置JDBC连接URL配置项
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置数据库用户名配置项
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置数据库密码配置项
    props.setProperty(DatabaseConfig.STORAGE, JDBC_STORAGE); // 设置存储类型为jdbc
    props.setProperty(JdbcConfig.ADMIN_CONNECTION_POOL_MIN_IDLE, "aaa"); // 设置无效的管理操作连接池最小空闲连接数为非数字字符串"aaa"
    props.setProperty(JdbcConfig.ADMIN_CONNECTION_POOL_MAX_IDLE, "bbb"); // 设置无效的管理操作连接池最大空闲连接数为非数字字符串"bbb"
    props.setProperty(JdbcConfig.ADMIN_CONNECTION_POOL_MAX_TOTAL, "ccc"); // 设置无效的管理操作连接池最大总连接数为非数字字符串"ccc"

    // Act Assert
    assertThatThrownBy(() -> new JdbcConfig(new DatabaseConfig(props))) // 验证创建JdbcConfig实例时是否抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型是否为IllegalArgumentException
  }

  @Test
  public void
      constructor_PropertiesWithEmptyContactPointsGiven_ShouldThrowIllegalArgumentException() { // 测试方法：验证当连接点为空时，构造函数应抛出IllegalArgumentException异常
    // Arrange
    Properties props = new Properties(); // 创建Properties对象用于存储测试配置属性
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置数据库用户名配置项
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置数据库密码配置项
    props.setProperty(DatabaseConfig.STORAGE, JDBC_STORAGE); // 设置存储类型为jdbc

    // Act Assert
    assertThatThrownBy(() -> new JdbcConfig(new DatabaseConfig(props))) // 验证创建JdbcConfig实例时是否抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型是否为IllegalArgumentException
  }

  @Test
  public void constructor_PropertiesWithTableMetadataSchemaGiven_ShouldLoadProperly() { // 测试方法：验证当提供表元数据模式时，JdbcConfig构造函数能够正确加载配置
    // Arrange
    Properties props = new Properties(); // 创建Properties对象用于存储测试配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_JDBC_URL); // 设置JDBC连接URL配置项
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置数据库用户名配置项
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置数据库密码配置项
    props.setProperty(DatabaseConfig.STORAGE, JDBC_STORAGE); // 设置存储类型为jdbc
    props.setProperty(JdbcConfig.TABLE_METADATA_SCHEMA, ANY_METADATA_SCHEMA); // 设置表元数据模式名称

    // Act
    JdbcConfig config = new JdbcConfig(new DatabaseConfig(props)); // 使用配置属性创建DatabaseConfig对象，然后创建JdbcConfig实例

    // Assert
    assertThat(config.getJdbcUrl()).isEqualTo(ANY_JDBC_URL); // 验证JDBC URL是否正确加载
    assertThat(config.getUsername().isPresent()).isTrue(); // 验证用户名是否存在
    assertThat(config.getUsername().get()).isEqualTo(ANY_USERNAME); // 验证用户名值是否正确
    assertThat(config.getPassword().isPresent()).isTrue(); // 验证密码是否存在
    assertThat(config.getPassword().get()).isEqualTo(ANY_PASSWORD); // 验证密码值是否正确
    assertThat(config.getMetadataSchema()).isEqualTo(ANY_METADATA_SCHEMA); // 验证元数据模式名称是否正确
  }

  @Test
  public void
      constructor_PropertiesWithSmallKeyColumnSizeGiven_ShouldThrowIllegalArgumentException() { // 测试方法：验证当键列大小过小时，构造函数应抛出IllegalArgumentException异常
    // Arrange
    Properties props1 = new Properties(); // 创建第一个Properties对象用于测试MySQL可变键列大小
    props1.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_JDBC_URL); // 设置JDBC连接URL配置项
    props1.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置数据库用户名配置项
    props1.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置数据库密码配置项
    props1.setProperty(DatabaseConfig.STORAGE, JDBC_STORAGE); // 设置存储类型为jdbc
    props1.setProperty(JdbcConfig.MYSQL_VARIABLE_KEY_COLUMN_SIZE, "32"); // 设置过小的MySQL可变键列大小为32
    Properties props2 = new Properties(); // 创建第二个Properties对象用于测试Oracle可变键列大小
    props2.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_JDBC_URL); // 设置JDBC连接URL配置项
    props2.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置数据库用户名配置项
    props2.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置数据库密码配置项
    props2.setProperty(DatabaseConfig.STORAGE, JDBC_STORAGE); // 设置存储类型为jdbc
    props2.setProperty(JdbcConfig.ORACLE_VARIABLE_KEY_COLUMN_SIZE, "32"); // 设置过小的Oracle可变键列大小为32
    Properties props3 = new Properties(); // 创建第三个Properties对象用于测试DB2可变键列大小
    props3.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_JDBC_URL); // 设置JDBC连接URL配置项
    props3.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置数据库用户名配置项
    props3.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置数据库密码配置项
    props3.setProperty(DatabaseConfig.STORAGE, JDBC_STORAGE); // 设置存储类型为jdbc
    props3.setProperty(JdbcConfig.DB2_VARIABLE_KEY_COLUMN_SIZE, "32"); // 设置过小的DB2可变键列大小为32

    // Act Assert
    assertThatThrownBy(() -> new JdbcConfig(new DatabaseConfig(props1))) // 验证使用props1创建JdbcConfig实例时是否抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型是否为IllegalArgumentException
    assertThatThrownBy(() -> new JdbcConfig(new DatabaseConfig(props2))) // 验证使用props2创建JdbcConfig实例时是否抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型是否为IllegalArgumentException
    assertThatThrownBy(() -> new JdbcConfig(new DatabaseConfig(props3))) // 验证使用props3创建JdbcConfig实例时是否抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型是否为IllegalArgumentException
  }
}
