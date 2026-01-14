package com.scalar.db.config; // 指定当前类所在的包路径，位于config包下

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于编写测试断言
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ的异常断言方法，用于验证异常抛出

import java.util.Collections; // 导入Java集合工具类，用于创建不可修改的集合
import java.util.Properties; // 导入Java Properties类，用于管理配置属性键值对
import org.junit.jupiter.api.Test; // 导入JUnit 5的Test注解，标记测试方法

public class DatabaseConfigTest { // DatabaseConfig的单元测试类，用于验证DatabaseConfig配置加载的各种场景和边界条件
  private static final String ANY_HOST = "localhost"; // 定义测试用的主机地址常量，用于模拟数据库连接点
  private static final int ANY_PORT = 9999; // 定义测试用的端口号常量，用于模拟数据库连接端口
  private static final String ANY_USERNAME = "username"; // 定义测试用的用户名常量，用于模拟数据库认证用户
  private static final String ANY_PASSWORD = "password"; // 定义测试用的密码常量，用于模拟数据库认证密码
  private static final String ANY_TRUE = "true"; // 定义测试用的布尔值true字符串常量，用于启用配置选项
  private static final String ANY_FALSE = "false"; // 定义测试用的布尔值false字符串常量，用于禁用配置选项

  @Test // 使用JUnit 5的Test注解，标记以下方法为测试方法
  public void constructor_PropertiesWithoutPortGiven_ShouldLoadProperly() { // 测试方法：验证构造函数在未提供端口号时能正确加载默认配置
    // Arrange // 测试准备阶段：设置测试所需的输入数据和环境
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_HOST); // 设置数据库连接点配置为本地主机
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置数据库用户名配置
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置数据库密码配置

    // Act // 测试执行阶段：调用被测试的方法
    DatabaseConfig config = new DatabaseConfig(props); // 使用Properties对象创建DatabaseConfig实例

    // Assert // 测试断言阶段：验证执行结果是否符合预期
    assertThat(config.getContactPoints()).isEqualTo(Collections.singletonList(ANY_HOST)); // 验证连接点配置是否正确加载为包含localhost的列表
    assertThat(config.getContactPort()).isEqualTo(0); // 验证未设置端口时默认值为0（表示使用默认端口）
    assertThat(config.getUsername().isPresent()).isTrue(); // 验证用户名Optional对象存在
    assertThat(config.getUsername().get()).isEqualTo(ANY_USERNAME); // 验证用户名值是否正确
    assertThat(config.getPassword().isPresent()).isTrue(); // 验证密码Optional对象存在
    assertThat(config.getPassword().get()).isEqualTo(ANY_PASSWORD); // 验证密码值是否正确
    assertThat(config.getStorage()).isEqualTo("cassandra"); // 验证存储类型默认为cassandra
    assertThat(config.getTransactionManager()).isEqualTo("consensus-commit"); // 验证事务管理器默认为consensus-commit
    assertThat(config.getMetadataCacheExpirationTimeSecs()) // 验证元数据缓存过期时间是否使用默认值
        .isEqualTo(DatabaseConfig.DEFAULT_METADATA_CACHE_EXPIRATION_TIME_SECS); // 断言元数据缓存过期时间等于默认常量值
    assertThat(config.getActiveTransactionManagementExpirationTimeMillis()).isEqualTo(-1); // 验证活动事务管理过期时间默认为-1（表示不限制）
    assertThat(config.isCrossPartitionScanEnabled()).isFalse(); // 验证跨分区扫描功能默认禁用
    assertThat(config.isCrossPartitionScanFilteringEnabled()).isFalse(); // 验证跨分区扫描过滤功能默认禁用
    assertThat(config.isCrossPartitionScanOrderingEnabled()).isFalse(); // 验证跨分区扫描排序功能默认禁用
    assertThat(config.getScanFetchSize()).isEqualTo(10); // 验证扫描获取大小默认为10
  } // 测试方法结束

  @Test // 使用JUnit 5的Test注解，标记以下方法为测试方法
  public void constructor_PropertiesWithoutUsernameGiven_ShouldLoadProperly() { // 测试方法：验证构造函数在未提供用户名时能正确加载配置
    // Arrange // 测试准备阶段：设置测试所需的输入数据和环境
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_HOST); // 设置数据库连接点配置为本地主机
    props.setProperty(DatabaseConfig.CONTACT_PORT, Integer.toString(ANY_PORT)); // 设置数据库端口配置为9999
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置数据库密码配置

    // Act // 测试执行阶段：调用被测试的方法
    DatabaseConfig config = new DatabaseConfig(props); // 使用Properties对象创建DatabaseConfig实例

    // Assert // 测试断言阶段：验证执行结果是否符合预期
    assertThat(config.getContactPoints()).isEqualTo(Collections.singletonList(ANY_HOST)); // 验证连接点配置是否正确加载为包含localhost的列表
    assertThat(config.getContactPort()).isEqualTo(ANY_PORT); // 验证端口配置是否正确加载为9999
    assertThat(config.getUsername().isPresent()).isFalse(); // 验证未设置用户名时Optional对象为空
    assertThat(config.getPassword().isPresent()).isTrue(); // 验证密码Optional对象存在
    assertThat(config.getPassword().get()).isEqualTo(ANY_PASSWORD); // 验证密码值是否正确
    assertThat(config.getStorage()).isEqualTo("cassandra"); // 验证存储类型默认为cassandra
    assertThat(config.getTransactionManager()).isEqualTo("consensus-commit"); // 验证事务管理器默认为consensus-commit
    assertThat(config.getMetadataCacheExpirationTimeSecs()) // 验证元数据缓存过期时间是否使用默认值
        .isEqualTo(DatabaseConfig.DEFAULT_METADATA_CACHE_EXPIRATION_TIME_SECS); // 断言元数据缓存过期时间等于默认常量值
    assertThat(config.getActiveTransactionManagementExpirationTimeMillis()).isEqualTo(-1); // 验证活动事务管理过期时间默认为-1（表示不限制）
    assertThat(config.getDefaultNamespaceName()).isEmpty(); // 验证默认命名空间为空Optional
    assertThat(config.isCrossPartitionScanEnabled()).isFalse(); // 验证跨分区扫描功能默认禁用
    assertThat(config.isCrossPartitionScanFilteringEnabled()).isFalse(); // 验证跨分区扫描过滤功能默认禁用
    assertThat(config.isCrossPartitionScanOrderingEnabled()).isFalse(); // 验证跨分区扫描排序功能默认禁用
    assertThat(config.getScanFetchSize()).isEqualTo(10); // 验证扫描获取大小默认为10
  } // 测试方法结束

  @Test // 使用JUnit 5的Test注解，标记以下方法为测试方法
  public void constructor_PropertiesWithoutPasswordGiven_ShouldLoadProperly() { // 测试方法：验证构造函数在未提供密码时能正确加载配置
    // Arrange // 测试准备阶段：设置测试所需的输入数据和环境
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_HOST); // 设置数据库连接点配置为本地主机
    props.setProperty(DatabaseConfig.CONTACT_PORT, Integer.toString(ANY_PORT)); // 设置数据库端口配置为9999
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置数据库用户名配置

    // Act // 测试执行阶段：调用被测试的方法
    DatabaseConfig config = new DatabaseConfig(props); // 使用Properties对象创建DatabaseConfig实例

    // Assert // 测试断言阶段：验证执行结果是否符合预期
    assertThat(config.getContactPoints()).isEqualTo(Collections.singletonList(ANY_HOST)); // 验证连接点配置是否正确加载为包含localhost的列表
    assertThat(config.getContactPort()).isEqualTo(ANY_PORT); // 验证端口配置是否正确加载为9999
    assertThat(config.getUsername().isPresent()).isTrue(); // 验证用户名Optional对象存在
    assertThat(config.getUsername().get()).isEqualTo(ANY_USERNAME); // 验证用户名值是否正确
    assertThat(config.getPassword().isPresent()).isFalse(); // 验证未设置密码时Optional对象为空
    assertThat(config.getStorage()).isEqualTo("cassandra"); // 验证存储类型默认为cassandra
    assertThat(config.getTransactionManager()).isEqualTo("consensus-commit"); // 验证事务管理器默认为consensus-commit
    assertThat(config.getMetadataCacheExpirationTimeSecs()) // 验证元数据缓存过期时间是否使用默认值
        .isEqualTo(DatabaseConfig.DEFAULT_METADATA_CACHE_EXPIRATION_TIME_SECS); // 断言元数据缓存过期时间等于默认常量值
    assertThat(config.getActiveTransactionManagementExpirationTimeMillis()).isEqualTo(-1); // 验证活动事务管理过期时间默认为-1（表示不限制）
    assertThat(config.getDefaultNamespaceName()).isEmpty(); // 验证默认命名空间为空Optional
    assertThat(config.isCrossPartitionScanEnabled()).isFalse(); // 验证跨分区扫描功能默认禁用
    assertThat(config.isCrossPartitionScanFilteringEnabled()).isFalse(); // 验证跨分区扫描过滤功能默认禁用
    assertThat(config.isCrossPartitionScanOrderingEnabled()).isFalse(); // 验证跨分区扫描排序功能默认禁用
    assertThat(config.getScanFetchSize()).isEqualTo(10); // 验证扫描获取大小默认为10
  } // 测试方法结束

  @Test // 使用JUnit 5的Test注解，标记以下方法为测试方法
  public void constructor_PropertiesWithPortGiven_ShouldLoadProperly() { // 测试方法：验证构造函数在提供完整配置时能正确加载所有属性
    // Arrange // 测试准备阶段：设置测试所需的输入数据和环境
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_HOST); // 设置数据库连接点配置为本地主机
    props.setProperty(DatabaseConfig.CONTACT_PORT, Integer.toString(ANY_PORT)); // 设置数据库端口配置为9999
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置数据库用户名配置
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置数据库密码配置

    // Act // 测试执行阶段：调用被测试的方法
    DatabaseConfig config = new DatabaseConfig(props); // 使用Properties对象创建DatabaseConfig实例

    // Assert // 测试断言阶段：验证执行结果是否符合预期
    assertThat(config.getContactPoints()).isEqualTo(Collections.singletonList(ANY_HOST)); // 验证连接点配置是否正确加载为包含localhost的列表
    assertThat(config.getContactPort()).isEqualTo(ANY_PORT); // 验证端口配置是否正确加载为9999
    assertThat(config.getUsername().isPresent()).isTrue(); // 验证用户名Optional对象存在
    assertThat(config.getUsername().get()).isEqualTo(ANY_USERNAME); // 验证用户名值是否正确
    assertThat(config.getPassword().isPresent()).isTrue(); // 验证密码Optional对象存在
    assertThat(config.getPassword().get()).isEqualTo(ANY_PASSWORD); // 验证密码值是否正确
    assertThat(config.getStorage()).isEqualTo("cassandra"); // 验证存储类型默认为cassandra
    assertThat(config.getTransactionManager()).isEqualTo("consensus-commit"); // 验证事务管理器默认为consensus-commit
    assertThat(config.getMetadataCacheExpirationTimeSecs()) // 验证元数据缓存过期时间是否使用默认值
        .isEqualTo(DatabaseConfig.DEFAULT_METADATA_CACHE_EXPIRATION_TIME_SECS); // 断言元数据缓存过期时间等于默认常量值
    assertThat(config.getActiveTransactionManagementExpirationTimeMillis()).isEqualTo(-1); // 验证活动事务管理过期时间默认为-1（表示不限制）
    assertThat(config.getDefaultNamespaceName()).isEmpty(); // 验证默认命名空间为空Optional
    assertThat(config.isCrossPartitionScanEnabled()).isFalse(); // 验证跨分区扫描功能默认禁用
    assertThat(config.isCrossPartitionScanFilteringEnabled()).isFalse(); // 验证跨分区扫描过滤功能默认禁用
    assertThat(config.isCrossPartitionScanOrderingEnabled()).isFalse(); // 验证跨分区扫描排序功能默认禁用
    assertThat(config.getScanFetchSize()).isEqualTo(10); // 验证扫描获取大小默认为10
  } // 测试方法结束

  @Test // 使用JUnit 5的Test注解，标记以下方法为测试方法
  public void constructor_PropertiesWithNegativePortGiven_ShouldThrowIllegalArgumentException() { // 测试方法：验证构造函数在提供负数端口时应抛出IllegalArgumentException异常
    // Arrange // 测试准备阶段：设置测试所需的输入数据和环境
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_HOST); // 设置数据库连接点配置为本地主机
    props.setProperty(DatabaseConfig.CONTACT_PORT, Integer.toString(-1)); // 设置数据库端口配置为非法的负数-1
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置数据库用户名配置
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置数据库密码配置

    // Act Assert // 测试执行和断言阶段合并：验证调用构造函数时会抛出IllegalArgumentException
    assertThatThrownBy(() -> new DatabaseConfig(props)) // 使用AssertJ的异常断言，验证lambda表达式执行时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型为IllegalArgumentException
  } // 测试方法结束

  @Test // 使用JUnit 5的Test注解，标记以下方法为测试方法
  public void constructor_PropertiesWithCassandraGiven_ShouldLoadProperly() { // 测试方法：验证构造函数在设置Cassandra存储类型时能正确加载配置
    // Arrange // 测试准备阶段：设置测试所需的输入数据和环境
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_HOST); // 设置数据库连接点配置为本地主机
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置数据库用户名配置
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置数据库密码配置
    props.setProperty(DatabaseConfig.STORAGE, "cassandra"); // 显式设置存储类型为cassandra

    // Act // 测试执行阶段：调用被测试的方法
    DatabaseConfig config = new DatabaseConfig(props); // 使用Properties对象创建DatabaseConfig实例

    // Assert // 测试断言阶段：验证执行结果是否符合预期
    assertThat(config.getContactPoints()).isEqualTo(Collections.singletonList(ANY_HOST)); // 验证连接点配置是否正确加载为包含localhost的列表
    assertThat(config.getContactPort()).isEqualTo(0); // 验证未设置端口时默认值为0（表示使用默认端口）
    assertThat(config.getUsername().isPresent()).isTrue(); // 验证用户名Optional对象存在
    assertThat(config.getUsername().get()).isEqualTo(ANY_USERNAME); // 验证用户名值是否正确
    assertThat(config.getPassword().isPresent()).isTrue(); // 验证密码Optional对象存在
    assertThat(config.getPassword().get()).isEqualTo(ANY_PASSWORD); // 验证密码值是否正确
    assertThat(config.getStorage()).isEqualTo("cassandra"); // 验证存储类型正确加载为cassandra
  } // 测试方法结束

  @Test // 使用JUnit 5的Test注解，标记以下方法为测试方法
  public void constructor_PropertiesWithCosmosGiven_ShouldLoadProperly() { // 测试方法：验证构造函数在设置Cosmos DB存储类型时能正确加载配置
    // Arrange // 测试准备阶段：设置测试所需的输入数据和环境
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_HOST); // 设置数据库连接点配置为本地主机
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置数据库用户名配置
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置数据库密码配置
    props.setProperty(DatabaseConfig.STORAGE, "cosmos"); // 显式设置存储类型为cosmos（Azure Cosmos DB）

    // Act // 测试执行阶段：调用被测试的方法
    DatabaseConfig config = new DatabaseConfig(props); // 使用Properties对象创建DatabaseConfig实例

    // Assert // 测试断言阶段：验证执行结果是否符合预期
    assertThat(config.getContactPoints()).isEqualTo(Collections.singletonList(ANY_HOST)); // 验证连接点配置是否正确加载为包含localhost的列表
    assertThat(config.getContactPort()).isEqualTo(0); // 验证未设置端口时默认值为0（表示使用默认端口）
    assertThat(config.getUsername().isPresent()).isTrue(); // 验证用户名Optional对象存在
    assertThat(config.getUsername().get()).isEqualTo(ANY_USERNAME); // 验证用户名值是否正确
    assertThat(config.getPassword().isPresent()).isTrue(); // 验证密码Optional对象存在
    assertThat(config.getPassword().get()).isEqualTo(ANY_PASSWORD); // 验证密码值是否正确
    assertThat(config.getStorage()).isEqualTo("cosmos"); // 验证存储类型正确加载为cosmos
  } // 测试方法结束

  @Test // 使用JUnit 5的Test注解，标记以下方法为测试方法
  public void constructor_PropertiesWithDynamoGiven_ShouldLoadProperly() { // 测试方法：验证构造函数在设置DynamoDB存储类型时能正确加载配置
    // Arrange // 测试准备阶段：设置测试所需的输入数据和环境
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_HOST); // 设置数据库连接点配置为本地主机
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置数据库用户名配置
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置数据库密码配置
    props.setProperty(DatabaseConfig.STORAGE, "dynamo"); // 显式设置存储类型为dynamo（Amazon DynamoDB）

    // Act // 测试执行阶段：调用被测试的方法
    DatabaseConfig config = new DatabaseConfig(props); // 使用Properties对象创建DatabaseConfig实例

    // Assert // 测试断言阶段：验证执行结果是否符合预期
    assertThat(config.getContactPoints()).isEqualTo(Collections.singletonList(ANY_HOST)); // 验证连接点配置是否正确加载为包含localhost的列表
    assertThat(config.getContactPort()).isEqualTo(0); // 验证未设置端口时默认值为0（表示使用默认端口）
    assertThat(config.getUsername().isPresent()).isTrue(); // 验证用户名Optional对象存在
    assertThat(config.getUsername().get()).isEqualTo(ANY_USERNAME); // 验证用户名值是否正确
    assertThat(config.getPassword().isPresent()).isTrue(); // 验证密码Optional对象存在
    assertThat(config.getPassword().get()).isEqualTo(ANY_PASSWORD); // 验证密码值是否正确
    assertThat(config.getStorage()).isEqualTo("dynamo"); // 验证存储类型正确加载为dynamo
  } // 测试方法结束

  @Test // 使用JUnit 5的Test注解，标记以下方法为测试方法
  public void constructor_PropertiesWithJdbcGiven_ShouldLoadProperly() { // 测试方法：验证构造函数在设置JDBC存储类型时能正确加载配置
    // Arrange // 测试准备阶段：设置测试所需的输入数据和环境
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_HOST); // 设置数据库连接点配置为本地主机
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置数据库用户名配置
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置数据库密码配置
    props.setProperty(DatabaseConfig.STORAGE, "jdbc"); // 显式设置存储类型为jdbc（关系型数据库）

    // Act // 测试执行阶段：调用被测试的方法
    DatabaseConfig config = new DatabaseConfig(props); // 使用Properties对象创建DatabaseConfig实例

    // Assert // 测试断言阶段：验证执行结果是否符合预期
    assertThat(config.getContactPoints()).isEqualTo(Collections.singletonList(ANY_HOST)); // 验证连接点配置是否正确加载为包含localhost的列表
    assertThat(config.getContactPort()).isEqualTo(0); // 验证未设置端口时默认值为0（表示使用默认端口）
    assertThat(config.getUsername().isPresent()).isTrue(); // 验证用户名Optional对象存在
    assertThat(config.getUsername().get()).isEqualTo(ANY_USERNAME); // 验证用户名值是否正确
    assertThat(config.getPassword().isPresent()).isTrue(); // 验证密码Optional对象存在
    assertThat(config.getPassword().get()).isEqualTo(ANY_PASSWORD); // 验证密码值是否正确
    assertThat(config.getStorage()).isEqualTo("jdbc"); // 验证存储类型正确加载为jdbc
  } // 测试方法结束

  @Test // 使用JUnit 5的Test注解，标记以下方法为测试方法
  public void constructor_PropertiesWithMultiStorageGiven_ShouldLoadProperly() { // 测试方法：验证构造函数在设置Multi-Storage存储类型时能正确加载配置
    // Arrange // 测试准备阶段：设置测试所需的输入数据和环境
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.STORAGE, "multi-storage"); // 显式设置存储类型为multi-storage（多存储组合模式）

    // Act // 测试执行阶段：调用被测试的方法
    DatabaseConfig config = new DatabaseConfig(props); // 使用Properties对象创建DatabaseConfig实例

    // Assert // 测试断言阶段：验证执行结果是否符合预期
    assertThat(config.getContactPoints()).isEmpty(); // 验证multi-storage模式下连接点列表为空
    assertThat(config.getContactPort()).isEqualTo(0); // 验证端口配置为0
    assertThat(config.getUsername().isPresent()).isFalse(); // 验证用户名Optional对象为空
    assertThat(config.getPassword().isPresent()).isFalse(); // 验证密码Optional对象为空
    assertThat(config.getStorage()).isEqualTo("multi-storage"); // 验证存储类型正确加载为multi-storage
  } // 测试方法结束

  @Test // 使用JUnit 5的Test注解，标记以下方法为测试方法
  public void
      constructor_PropertiesWithConsensusCommitTransactionManagerGiven_ShouldLoadProperly() { // 测试方法：验证构造函数在设置Consensus Commit事务管理器时能正确加载配置
    // Arrange // 测试准备阶段：设置测试所需的输入数据和环境
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_HOST); // 设置数据库连接点配置为本地主机
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置数据库用户名配置
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置数据库密码配置
    props.setProperty(DatabaseConfig.TRANSACTION_MANAGER, "consensus-commit"); // 显式设置事务管理器为consensus-commit（基于共识的分布式事务）

    // Act // 测试执行阶段：调用被测试的方法
    DatabaseConfig config = new DatabaseConfig(props); // 使用Properties对象创建DatabaseConfig实例

    // Assert // 测试断言阶段：验证执行结果是否符合预期
    assertThat(config.getContactPoints()).isEqualTo(Collections.singletonList(ANY_HOST)); // 验证连接点配置是否正确加载为包含localhost的列表
    assertThat(config.getContactPort()).isEqualTo(0); // 验证未设置端口时默认值为0（表示使用默认端口）
    assertThat(config.getUsername().isPresent()).isTrue(); // 验证用户名Optional对象存在
    assertThat(config.getUsername().get()).isEqualTo(ANY_USERNAME); // 验证用户名值是否正确
    assertThat(config.getPassword().isPresent()).isTrue(); // 验证密码Optional对象存在
    assertThat(config.getPassword().get()).isEqualTo(ANY_PASSWORD); // 验证密码值是否正确
    assertThat(config.getTransactionManager()).isEqualTo("consensus-commit"); // 验证事务管理器正确加载为consensus-commit
  } // 测试方法结束

  @Test // 使用JUnit 5的Test注解，标记以下方法为测试方法
  public void constructor_PropertiesWithJdbcTransactionManagerGiven_ShouldLoadProperly() { // 测试方法：验证构造函数在设置JDBC事务管理器时能正确加载配置
    // Arrange // 测试准备阶段：设置测试所需的输入数据和环境
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_HOST); // 设置数据库连接点配置为本地主机
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置数据库用户名配置
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置数据库密码配置
    props.setProperty(DatabaseConfig.TRANSACTION_MANAGER, "jdbc"); // 显式设置事务管理器为jdbc（基于JDBC的关系型数据库事务）

    // Act // 测试执行阶段：调用被测试的方法
    DatabaseConfig config = new DatabaseConfig(props); // 使用Properties对象创建DatabaseConfig实例

    // Assert // 测试断言阶段：验证执行结果是否符合预期
    assertThat(config.getContactPoints()).isEqualTo(Collections.singletonList(ANY_HOST)); // 验证连接点配置是否正确加载为包含localhost的列表
    assertThat(config.getContactPort()).isEqualTo(0); // 验证未设置端口时默认值为0（表示使用默认端口）
    assertThat(config.getUsername().isPresent()).isTrue(); // 验证用户名Optional对象存在
    assertThat(config.getUsername().get()).isEqualTo(ANY_USERNAME); // 验证用户名值是否正确
    assertThat(config.getPassword().isPresent()).isTrue(); // 验证密码Optional对象存在
    assertThat(config.getPassword().get()).isEqualTo(ANY_PASSWORD); // 验证密码值是否正确
    assertThat(config.getTransactionManager()).isEqualTo("jdbc"); // 验证事务管理器正确加载为jdbc
  } // 测试方法结束

  @Test // 使用JUnit 5的Test注解，标记以下方法为测试方法
  public void constructor_PropertiesWithTableMetadataExpirationTimeSecsGiven_ShouldLoadProperly() { // 测试方法：验证构造函数在设置元数据缓存过期时间时能正确加载配置
    // Arrange // 测试准备阶段：设置测试所需的输入数据和环境
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_HOST); // 设置数据库连接点配置为本地主机
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置数据库用户名配置
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置数据库密码配置
    props.setProperty(DatabaseConfig.METADATA_CACHE_EXPIRATION_TIME_SECS, "3600"); // 设置元数据缓存过期时间为3600秒（1小时）

    // Act // 测试执行阶段：调用被测试的方法
    DatabaseConfig config = new DatabaseConfig(props); // 使用Properties对象创建DatabaseConfig实例

    // Assert // 测试断言阶段：验证执行结果是否符合预期
    assertThat(config.getContactPoints()).isEqualTo(Collections.singletonList(ANY_HOST)); // 验证连接点配置是否正确加载为包含localhost的列表
    assertThat(config.getContactPort()).isEqualTo(0); // 验证未设置端口时默认值为0（表示使用默认端口）
    assertThat(config.getUsername().isPresent()).isTrue(); // 验证用户名Optional对象存在
    assertThat(config.getUsername().get()).isEqualTo(ANY_USERNAME); // 验证用户名值是否正确
    assertThat(config.getPassword().isPresent()).isTrue(); // 验证密码Optional对象存在
    assertThat(config.getPassword().get()).isEqualTo(ANY_PASSWORD); // 验证密码值是否正确
    assertThat(config.getMetadataCacheExpirationTimeSecs()).isEqualTo(3600); // 验证元数据缓存过期时间正确加载为3600秒
  } // 测试方法结束

  @Test // 使用JUnit 5的Test注解，标记以下方法为测试方法
  public void
      constructor_PropertiesWithActiveTransactionManagementExpirationTimeMillisGiven_ShouldLoadProperly() { // 测试方法：验证构造函数在设置活动事务管理过期时间时能正确加载配置
    // Arrange // 测试准备阶段：设置测试所需的输入数据和环境
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_HOST); // 设置数据库连接点配置为本地主机
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置数据库用户名配置
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置数据库密码配置
    props.setProperty(DatabaseConfig.ACTIVE_TRANSACTION_MANAGEMENT_EXPIRATION_TIME_MILLIS, "3600"); // 设置活动事务管理过期时间为3600毫秒

    // Act // 测试执行阶段：调用被测试的方法
    DatabaseConfig config = new DatabaseConfig(props); // 使用Properties对象创建DatabaseConfig实例

    // Assert // 测试断言阶段：验证执行结果是否符合预期
    assertThat(config.getContactPoints()).isEqualTo(Collections.singletonList(ANY_HOST)); // 验证连接点配置是否正确加载为包含localhost的列表
    assertThat(config.getContactPort()).isEqualTo(0); // 验证未设置端口时默认值为0（表示使用默认端口）
    assertThat(config.getUsername().isPresent()).isTrue(); // 验证用户名Optional对象存在
    assertThat(config.getUsername().get()).isEqualTo(ANY_USERNAME); // 验证用户名值是否正确
    assertThat(config.getPassword().isPresent()).isTrue(); // 验证密码Optional对象存在
    assertThat(config.getPassword().get()).isEqualTo(ANY_PASSWORD); // 验证密码值是否正确
    assertThat(config.getActiveTransactionManagementExpirationTimeMillis()).isEqualTo(3600); // 验证活动事务管理过期时间正确加载为3600毫秒
  } // 测试方法结束

  @Test // 使用JUnit 5的Test注解，标记以下方法为测试方法
  public void constructor_PropertiesWithDefaultNamespaceNameGiven_ShouldLoadProperly() { // 测试方法：验证构造函数在设置默认命名空间时能正确加载配置
    // Arrange // 测试准备阶段：设置测试所需的输入数据和环境
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_HOST); // 设置数据库连接点配置为本地主机
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置数据库用户名配置
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置数据库密码配置
    props.setProperty(DatabaseConfig.DEFAULT_NAMESPACE_NAME, "ns"); // 设置默认命名空间为"ns"

    // Act // 测试执行阶段：调用被测试的方法
    DatabaseConfig config = new DatabaseConfig(props); // 使用Properties对象创建DatabaseConfig实例

    // Assert // 测试断言阶段：验证执行结果是否符合预期
    assertThat(config.getContactPoints()).isEqualTo(Collections.singletonList(ANY_HOST)); // 验证连接点配置是否正确加载为包含localhost的列表
    assertThat(config.getContactPort()).isEqualTo(0); // 验证未设置端口时默认值为0（表示使用默认端口）
    assertThat(config.getUsername().isPresent()).isTrue(); // 验证用户名Optional对象存在
    assertThat(config.getUsername().get()).isEqualTo(ANY_USERNAME); // 验证用户名值是否正确
    assertThat(config.getPassword().isPresent()).isTrue(); // 验证密码Optional对象存在
    assertThat(config.getPassword().get()).isEqualTo(ANY_PASSWORD); // 验证密码值是否正确
    assertThat(config.getDefaultNamespaceName()).hasValue("ns"); // 验证默认命名空间正确加载为"ns"
  } // 测试方法结束

  @Test // 使用JUnit 5的Test注解，标记以下方法为测试方法
  public void constructor_PropertiesWithCrossPartitionScanSettingsGiven_ShouldLoadProperly() { // 测试方法：验证构造函数在设置跨分区扫描配置时能正确加载配置
    // Arrange // 测试准备阶段：设置测试所需的输入数据和环境
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_HOST); // 设置数据库连接点配置为本地主机
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置数据库用户名配置
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置数据库密码配置
    props.setProperty(DatabaseConfig.CROSS_PARTITION_SCAN, ANY_TRUE); // 启用跨分区扫描功能
    props.setProperty(DatabaseConfig.CROSS_PARTITION_SCAN_FILTERING, ANY_TRUE); // 启用跨分区扫描过滤功能
    props.setProperty(DatabaseConfig.CROSS_PARTITION_SCAN_ORDERING, ANY_FALSE); // 禁用跨分区扫描排序功能

    // Act // 测试执行阶段：调用被测试的方法
    DatabaseConfig config = new DatabaseConfig(props); // 使用Properties对象创建DatabaseConfig实例

    // Assert // 测试断言阶段：验证执行结果是否符合预期
    assertThat(config.getContactPoints()).isEqualTo(Collections.singletonList(ANY_HOST)); // 验证连接点配置是否正确加载为包含localhost的列表
    assertThat(config.getContactPort()).isEqualTo(0); // 验证未设置端口时默认值为0（表示使用默认端口）
    assertThat(config.getUsername().isPresent()).isTrue(); // 验证用户名Optional对象存在
    assertThat(config.getUsername().get()).isEqualTo(ANY_USERNAME); // 验证用户名值是否正确
    assertThat(config.getPassword().isPresent()).isTrue(); // 验证密码Optional对象存在
    assertThat(config.getPassword().get()).isEqualTo(ANY_PASSWORD); // 验证密码值是否正确
    assertThat(config.isCrossPartitionScanEnabled()).isTrue(); // 验证跨分区扫描功能已启用
    assertThat(config.isCrossPartitionScanFilteringEnabled()).isTrue(); // 验证跨分区扫描过滤功能已启用
    assertThat(config.isCrossPartitionScanOrderingEnabled()).isFalse(); // 验证跨分区扫描排序功能已禁用
  } // 测试方法结束

  @Test // 使用JUnit 5的Test注解，标记以下方法为测试方法
  public void
      constructor_PropertiesWithInvalidCrossPartitionScanSettingsGiven_ShouldThrowIllegalArgumentException() { // 测试方法：验证构造函数在设置无效的跨分区扫描配置时应抛出IllegalArgumentException异常
    // Arrange // 测试准备阶段：设置测试所需的输入数据和环境
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_HOST); // 设置数据库连接点配置为本地主机
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置数据库用户名配置
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置数据库密码配置
    props.setProperty(DatabaseConfig.CROSS_PARTITION_SCAN, ANY_FALSE); // 禁用跨分区扫描功能
    props.setProperty(DatabaseConfig.CROSS_PARTITION_SCAN_FILTERING, ANY_TRUE); // 启用跨分区扫描过滤功能（无效配置，因为主功能已禁用）
    props.setProperty(DatabaseConfig.CROSS_PARTITION_SCAN_ORDERING, ANY_TRUE); // 启用跨分区扫描排序功能（无效配置，因为主功能已禁用）

    // Act Assert // 测试执行和断言阶段合并：验证调用构造函数时会抛出IllegalArgumentException
    assertThatThrownBy(() -> new DatabaseConfig(props)) // 使用AssertJ的异常断言，验证lambda表达式执行时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型为IllegalArgumentException
  } // 测试方法结束

  @Test // 使用JUnit 5的Test注解，标记以下方法为测试方法
  public void constructor_PropertiesWithScanFetchSizeGiven_ShouldLoadProperly() { // 测试方法：验证构造函数在设置扫描获取大小时能正确加载配置
    // Arrange // 测试准备阶段：设置测试所需的输入数据和环境
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.SCAN_FETCH_SIZE, "1000"); // 设置扫描获取大小为1000（每次从数据库获取的记录数）

    // Act // 测试执行阶段：调用被测试的方法
    DatabaseConfig config = new DatabaseConfig(props); // 使用Properties对象创建DatabaseConfig实例

    // Assert // 测试断言阶段：验证执行结果是否符合预期
    assertThat(config.getScanFetchSize()).isEqualTo(1000); // 验证扫描获取大小正确加载为1000
  } // 测试方法结束
} // 测试类结束