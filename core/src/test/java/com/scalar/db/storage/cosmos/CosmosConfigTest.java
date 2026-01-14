package com.scalar.db.storage.cosmos; // 定义包路径，属于Cosmos存储实现的测试包

import static org.assertj.core.api.Assertions.assertThat; // 静态导入AssertJ的断言方法，用于测试验证
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 静态导入AssertJ的异常断言方法，用于验证异常抛出

import com.scalar.db.config.DatabaseConfig; // 导入ScalarDB核心配置类，用于封装数据库配置信息
import java.util.Properties; // 导入Java标准Properties类，用于存储键值对形式的配置属性
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法

public class CosmosConfigTest { // 测试类：用于验证CosmosConfig配置类的正确性，确保各种配置场景下都能正确加载或抛出预期异常

  private static final String ANY_ENDPOINT = "http://localhost:8081"; // 测试常量：任意Cosmos端点地址，用于测试配置加载
  private static final String ANY_KEY = "any_key"; // 测试常量：任意Cosmos访问密钥，用于身份验证
  private static final String COSMOS_STORAGE = "cosmos"; // 测试常量：存储类型标识，指定使用Cosmos存储
  private static final String ANY_TABLE_METADATA_DATABASE = "any_database"; // 测试常量：任意元数据数据库名称，用于存储表元数据
  private static final String ANY_CONSISTENCY_LEVEL = "any_consistency_level"; // 测试常量：任意一致性级别，用于测试一致性配置

  @Test // JUnit5注解：标记以下方法为测试方法
  public void constructor_AllPropertiesGiven_ShouldLoadProperly() { // 测试方法：验证当提供所有必需属性时，CosmosConfig构造函数能正确加载配置
    // Arrange // 测试阶段：准备测试数据和环境
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_ENDPOINT); // 设置Cosmos端点地址配置项
    props.setProperty(DatabaseConfig.PASSWORD, ANY_KEY); // 设置Cosmos访问密钥配置项
    props.setProperty(DatabaseConfig.STORAGE, COSMOS_STORAGE); // 设置存储类型为cosmos
    props.setProperty(DatabaseConfig.SYSTEM_NAMESPACE_NAME, ANY_TABLE_METADATA_DATABASE); // 设置系统命名空间名称（元数据数据库）
    props.setProperty(CosmosConfig.CONSISTENCY_LEVEL, ANY_CONSISTENCY_LEVEL); // 设置Cosmos一致性级别

    // Act // 测试阶段：执行被测试的操作
    CosmosConfig config = new CosmosConfig(new DatabaseConfig(props)); // 使用DatabaseConfig包装Properties，创建CosmosConfig实例

    // Assert // 测试阶段：验证执行结果是否符合预期
    assertThat(config.getEndpoint()).isEqualTo(ANY_ENDPOINT); // 断言：验证配置的端点地址是否正确
    assertThat(config.getKey()).isEqualTo(ANY_KEY); // 断言：验证配置的访问密钥是否正确
    assertThat(config.getMetadataDatabase()).isEqualTo(ANY_TABLE_METADATA_DATABASE); // 断言：验证元数据数据库名称是否正确
    assertThat(config.getConsistencyLevel()).hasValue(ANY_CONSISTENCY_LEVEL); // 断言：验证一致性级别是否正确设置
  }

  @Test // JUnit5注解：标记以下方法为测试方法
  public void constructor_WithoutStorage_ShouldThrowIllegalArgumentException() { // 测试方法：验证当未指定存储类型时，构造函数应抛出IllegalArgumentException异常
    // Arrange // 测试阶段：准备测试数据和环境
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_ENDPOINT); // 设置Cosmos端点地址配置项
    props.setProperty(DatabaseConfig.PASSWORD, ANY_KEY); // 设置Cosmos访问密钥配置项

    // Act Assert // 测试阶段：执行操作并同时验证异常
    assertThatThrownBy(() -> new CosmosConfig(new DatabaseConfig(props))) // 验证：当调用构造函数时应抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言：抛出的异常类型应为IllegalArgumentException
  }

  @Test // JUnit5注解：标记以下方法为测试方法
  public void constructor_WithoutSystemNamespaceNameAndConsistencyLevel_ShouldLoadProperly() { // 测试方法：验证当未指定系统命名空间和一致性级别时，应使用默认值正确加载配置
    // Arrange // 测试阶段：准备测试数据和环境
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_ENDPOINT); // 设置Cosmos端点地址配置项
    props.setProperty(DatabaseConfig.PASSWORD, ANY_KEY); // 设置Cosmos访问密钥配置项
    props.setProperty(DatabaseConfig.STORAGE, COSMOS_STORAGE); // 设置存储类型为cosmos

    // Act // 测试阶段：执行被测试的操作
    CosmosConfig config = new CosmosConfig(new DatabaseConfig(props)); // 使用DatabaseConfig包装Properties，创建CosmosConfig实例

    // Assert // 测试阶段：验证执行结果是否符合预期
    assertThat(config.getEndpoint()).isEqualTo(ANY_ENDPOINT); // 断言：验证配置的端点地址是否正确
    assertThat(config.getKey()).isEqualTo(ANY_KEY); // 断言：验证配置的访问密钥是否正确
    assertThat(config.getMetadataDatabase()) // 断言：验证元数据数据库名称
        .isEqualTo(DatabaseConfig.DEFAULT_SYSTEM_NAMESPACE_NAME); // 应使用默认的系统命名空间名称
    assertThat(config.getConsistencyLevel()).isEmpty(); // 断言：验证一致性级别应为空（Optional.empty）
  }

  @Test // JUnit5注解：标记以下方法为测试方法
  public void constructor_WithTableMetadataDatabaseGiven_ShouldLoadProperly() { // 测试方法：验证当使用TABLE_METADATA_DATABASE属性时，应正确加载配置
    // Arrange // 测试阶段：准备测试数据和环境
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_ENDPOINT); // 设置Cosmos端点地址配置项
    props.setProperty(DatabaseConfig.PASSWORD, ANY_KEY); // 设置Cosmos访问密钥配置项
    props.setProperty(DatabaseConfig.STORAGE, COSMOS_STORAGE); // 设置存储类型为cosmos
    props.setProperty(CosmosConfig.TABLE_METADATA_DATABASE, ANY_TABLE_METADATA_DATABASE); // 设置表元数据数据库名称

    // Act // 测试阶段：执行被测试的操作
    CosmosConfig config = new CosmosConfig(new DatabaseConfig(props)); // 使用DatabaseConfig包装Properties，创建CosmosConfig实例

    // Assert // 测试阶段：验证执行结果是否符合预期
    assertThat(config.getEndpoint()).isEqualTo(ANY_ENDPOINT); // 断言：验证配置的端点地址是否正确
    assertThat(config.getKey()).isEqualTo(ANY_KEY); // 断言：验证配置的访问密钥是否正确
    assertThat(config.getMetadataDatabase()).isEqualTo(ANY_TABLE_METADATA_DATABASE); // 断言：验证元数据数据库名称是否正确
    assertThat(config.getConsistencyLevel()).isEmpty(); // 断言：验证一致性级别应为空（Optional.empty）
  }

  @Test // JUnit5注解：标记以下方法为测试方法
  public void
      constructor_PropertiesWithEmptyContactPointsGiven_ShouldThrowIllegalArgumentException() { // 测试方法：验证当端点地址为空时，构造函数应抛出IllegalArgumentException异常
    // Arrange // 测试阶段：准备测试数据和环境
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.PASSWORD, ANY_KEY); // 设置Cosmos访问密钥配置项
    props.setProperty(DatabaseConfig.STORAGE, COSMOS_STORAGE); // 设置存储类型为cosmos

    // Act // 测试阶段：执行被测试的操作
    assertThatThrownBy(() -> new CosmosConfig(new DatabaseConfig(props))) // 验证：当调用构造函数时应抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言：抛出的异常类型应为IllegalArgumentException
  }
} // 类结束：CosmosConfigTest测试类定义结束
