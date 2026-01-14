package com.scalar.db.storage.dynamo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.scalar.db.config.DatabaseConfig;
import java.util.Properties;
import org.junit.jupiter.api.Test;

public class DynamoConfigTest { // DynamoConfig测试类，用于验证DynamoDB配置的加载逻辑和属性解析

  private static final String ANY_REGION = "any_region"; // 测试用的任意AWS区域配置值
  private static final String ANY_ACCESS_KEY_ID = "any_access_key_id"; // 测试用的任意AWS访问密钥ID
  private static final String ANY_SECRET_ACCESS_ID = "any_secret_access_id"; // 测试用的任意AWS秘密访问密钥
  private static final String DYNAMO_STORAGE = "dynamo"; // DynamoDB存储类型的配置标识
  private static final String ANY_ENDPOINT_OVERRIDE = "http://localhost:8000"; // 测试用的任意端点覆盖配置，用于本地DynamoDB
  private static final String ANY_METADATA_NAMESPACE = "any_namespace"; // 测试用的任意元数据命名空间
  private static final String ANY_NAMESPACE_PREFIX = "any_prefix"; // 测试用的任意命名空间前缀

  @Test
  public void constructor_AllPropertiesGiven_ShouldLoadProperly() { // 测试构造函数：当提供所有属性时，应该正确加载配置
    // Arrange
    Properties props = new Properties(); // 创建属性对象用于存储配置参数
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_REGION); // 设置DynamoDB区域配置
    props.setProperty(DatabaseConfig.USERNAME, ANY_ACCESS_KEY_ID); // 设置AWS访问密钥ID
    props.setProperty(DatabaseConfig.PASSWORD, ANY_SECRET_ACCESS_ID); // 设置AWS秘密访问密钥
    props.setProperty(DatabaseConfig.STORAGE, DYNAMO_STORAGE); // 设置存储类型为DynamoDB
    props.setProperty(DatabaseConfig.SYSTEM_NAMESPACE_NAME, ANY_METADATA_NAMESPACE); // 设置系统元数据命名空间
    props.setProperty(DynamoConfig.ENDPOINT_OVERRIDE, ANY_ENDPOINT_OVERRIDE); // 设置DynamoDB端点覆盖配置
    props.setProperty(DynamoConfig.NAMESPACE_PREFIX, ANY_NAMESPACE_PREFIX); // 设置命名空间前缀

    // Act
    DynamoConfig config = new DynamoConfig(new DatabaseConfig(props)); // 创建DynamoConfig实例以加载配置

    // Assert
    assertThat(config.getRegion()).isEqualTo(ANY_REGION); // 验证区域配置是否正确加载
    assertThat(config.getAccessKeyId()).isEqualTo(ANY_ACCESS_KEY_ID); // 验证访问密钥ID是否正确加载
    assertThat(config.getSecretAccessKey()).isEqualTo(ANY_SECRET_ACCESS_ID); // 验证秘密访问密钥是否正确加载
    assertThat(config.getEndpointOverride().isPresent()).isTrue(); // 验证端点覆盖配置是否存在
    assertThat(config.getEndpointOverride().get()).isEqualTo(ANY_ENDPOINT_OVERRIDE); // 验证端点覆盖值是否正确
    assertThat(config.getMetadataNamespace()).isEqualTo(ANY_METADATA_NAMESPACE); // 验证元数据命名空间是否正确加载
    assertThat(config.getNamespacePrefix()).isPresent(); // 验证命名空间前缀是否存在
    assertThat(config.getNamespacePrefix().get()).isEqualTo(ANY_NAMESPACE_PREFIX); // 验证命名空间前缀值是否正确
  }

  @Test
  public void constructor_WithoutStorage_ShouldThrowIllegalArgumentException() { // 测试构造函数：当未指定存储类型时，应该抛出IllegalArgumentException异常
    // Arrange
    Properties props = new Properties(); // 创建属性对象用于存储配置参数
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_REGION); // 设置DynamoDB区域配置
    props.setProperty(DatabaseConfig.USERNAME, ANY_ACCESS_KEY_ID); // 设置AWS访问密钥ID
    props.setProperty(DatabaseConfig.PASSWORD, ANY_SECRET_ACCESS_ID); // 设置AWS秘密访问密钥
    props.setProperty(DatabaseConfig.SYSTEM_NAMESPACE_NAME, ANY_METADATA_NAMESPACE); // 设置系统元数据命名空间
    props.setProperty(DynamoConfig.ENDPOINT_OVERRIDE, ANY_ENDPOINT_OVERRIDE); // 设置DynamoDB端点覆盖配置

    // Act Assert
    assertThatThrownBy(() -> new DynamoConfig(new DatabaseConfig(props))) // 验证创建DynamoConfig实例时是否抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言异常类型为IllegalArgumentException
  }

  @Test
  public void constructor_PropertiesWithoutEndpointOverrideGiven_ShouldLoadProperly() { // 测试构造函数：当未提供端点覆盖配置时，应该正确加载其他配置
    // Arrange
    Properties props = new Properties(); // 创建属性对象用于存储配置参数
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_REGION); // 设置DynamoDB区域配置
    props.setProperty(DatabaseConfig.USERNAME, ANY_ACCESS_KEY_ID); // 设置AWS访问密钥ID
    props.setProperty(DatabaseConfig.PASSWORD, ANY_SECRET_ACCESS_ID); // 设置AWS秘密访问密钥
    props.setProperty(DatabaseConfig.STORAGE, DYNAMO_STORAGE); // 设置存储类型为DynamoDB
    props.setProperty(DatabaseConfig.SYSTEM_NAMESPACE_NAME, ANY_METADATA_NAMESPACE); // 设置系统元数据命名空间

    // Act
    DynamoConfig config = new DynamoConfig(new DatabaseConfig(props)); // 创建DynamoConfig实例以加载配置

    // Assert
    assertThat(config.getRegion()).isEqualTo(ANY_REGION); // 验证区域配置是否正确加载
    assertThat(config.getAccessKeyId()).isEqualTo(ANY_ACCESS_KEY_ID); // 验证访问密钥ID是否正确加载
    assertThat(config.getSecretAccessKey()).isEqualTo(ANY_SECRET_ACCESS_ID); // 验证秘密访问密钥是否正确加载
    assertThat(config.getEndpointOverride().isPresent()).isFalse(); // 验证端点覆盖配置不存在
    assertThat(config.getMetadataNamespace()).isEqualTo(ANY_METADATA_NAMESPACE); // 验证元数据命名空间是否正确加载
  }

  @Test
  public void constructor_PropertiesWithDeprecatedEndpointOverrideGiven_ShouldLoadProperly() { // 测试构造函数：当使用已弃用的端点覆盖配置键时，应该正确加载配置
    // Arrange
    Properties props = new Properties(); // 创建属性对象用于存储配置参数
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_REGION); // 设置DynamoDB区域配置
    props.setProperty(DatabaseConfig.STORAGE, DYNAMO_STORAGE); // 设置存储类型为DynamoDB
    props.setProperty("scalar.db.dynamo.endpoint-override", ANY_ENDPOINT_OVERRIDE); // 使用已弃用的配置键设置端点覆盖

    // Act
    DynamoConfig config = new DynamoConfig(new DatabaseConfig(props)); // 创建DynamoConfig实例以加载配置

    // Assert
    assertThat(config.getRegion()).isEqualTo(ANY_REGION); // 验证区域配置是否正确加载
    assertThat(config.getEndpointOverride().isPresent()).isTrue(); // 验证端点覆盖配置是否存在
    assertThat(config.getEndpointOverride().get()).isEqualTo(ANY_ENDPOINT_OVERRIDE); // 验证端点覆盖值是否正确
  }

  @Test
  public void constructor_PropertiesWithoutTableMetadataNamespaceGiven_ShouldLoadProperly() { // 测试构造函数：当未提供表元数据命名空间时，应该使用默认命名空间正确加载配置
    // Arrange
    Properties props = new Properties(); // 创建属性对象用于存储配置参数
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_REGION); // 设置DynamoDB区域配置
    props.setProperty(DatabaseConfig.USERNAME, ANY_ACCESS_KEY_ID); // 设置AWS访问密钥ID
    props.setProperty(DatabaseConfig.PASSWORD, ANY_SECRET_ACCESS_ID); // 设置AWS秘密访问密钥
    props.setProperty(DatabaseConfig.STORAGE, DYNAMO_STORAGE); // 设置存储类型为DynamoDB
    props.setProperty(DynamoConfig.ENDPOINT_OVERRIDE, ANY_ENDPOINT_OVERRIDE); // 设置DynamoDB端点覆盖配置

    // Act
    DynamoConfig config = new DynamoConfig(new DatabaseConfig(props)); // 创建DynamoConfig实例以加载配置

    // Assert
    assertThat(config.getRegion()).isEqualTo(ANY_REGION); // 验证区域配置是否正确加载
    assertThat(config.getAccessKeyId()).isEqualTo(ANY_ACCESS_KEY_ID); // 验证访问密钥ID是否正确加载
    assertThat(config.getSecretAccessKey()).isEqualTo(ANY_SECRET_ACCESS_ID); // 验证秘密访问密钥是否正确加载
    assertThat(config.getEndpointOverride().isPresent()).isTrue(); // 验证端点覆盖配置是否存在
    assertThat(config.getEndpointOverride().get()).isEqualTo(ANY_ENDPOINT_OVERRIDE); // 验证端点覆盖值是否正确
    assertThat(config.getMetadataNamespace()) // 验证元数据命名空间是否使用默认值
        .isEqualTo(DatabaseConfig.DEFAULT_SYSTEM_NAMESPACE_NAME); // 断言元数据命名空间等于默认系统命名空间
  }

  @Test
  public void constructor_PropertiesWithoutNamespacePrefixGiven_ShouldLoadProperly() { // 测试构造函数：当未提供命名空间前缀时，应该正确加载配置且前缀为空
    // Arrange
    Properties props = new Properties(); // 创建属性对象用于存储配置参数
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_REGION); // 设置DynamoDB区域配置
    props.setProperty(DatabaseConfig.USERNAME, ANY_ACCESS_KEY_ID); // 设置AWS访问密钥ID
    props.setProperty(DatabaseConfig.PASSWORD, ANY_SECRET_ACCESS_ID); // 设置AWS秘密访问密钥
    props.setProperty(DatabaseConfig.STORAGE, DYNAMO_STORAGE); // 设置存储类型为DynamoDB

    // Act
    DynamoConfig config = new DynamoConfig(new DatabaseConfig(props)); // 创建DynamoConfig实例以加载配置

    // Assert
    assertThat(config.getRegion()).isEqualTo(ANY_REGION); // 验证区域配置是否正确加载
    assertThat(config.getAccessKeyId()).isEqualTo(ANY_ACCESS_KEY_ID); // 验证访问密钥ID是否正确加载
    assertThat(config.getSecretAccessKey()).isEqualTo(ANY_SECRET_ACCESS_ID); // 验证秘密访问密钥是否正确加载
    assertThat(config.getNamespacePrefix()).isEmpty(); // 验证命名空间前缀为空
  }

  @Test
  public void
      constructor_PropertiesWithEmptyContactPointsGiven_ShouldThrowIllegalArgumentException() { // 测试构造函数：当联系点为空时，应该抛出IllegalArgumentException异常
    // Arrange
    Properties props = new Properties(); // 创建属性对象用于存储配置参数
    props.setProperty(DatabaseConfig.USERNAME, ANY_ACCESS_KEY_ID); // 设置AWS访问密钥ID
    props.setProperty(DatabaseConfig.PASSWORD, ANY_SECRET_ACCESS_ID); // 设置AWS秘密访问密钥
    props.setProperty(DatabaseConfig.STORAGE, DYNAMO_STORAGE); // 设置存储类型为DynamoDB

    // Act Assert
    assertThatThrownBy(() -> new DynamoConfig(new DatabaseConfig(props))) // 验证创建DynamoConfig实例时是否抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言异常类型为IllegalArgumentException
  }

  @Test
  public void constructor_PropertiesWithTableMetadataNamespaceGiven_ShouldLoadProperly() { // 测试构造函数：当提供表元数据命名空间时，应该正确加载配置
    // Arrange
    Properties props = new Properties(); // 创建属性对象用于存储配置参数
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_REGION); // 设置DynamoDB区域配置
    props.setProperty(DatabaseConfig.USERNAME, ANY_ACCESS_KEY_ID); // 设置AWS访问密钥ID
    props.setProperty(DatabaseConfig.PASSWORD, ANY_SECRET_ACCESS_ID); // 设置AWS秘密访问密钥
    props.setProperty(DatabaseConfig.STORAGE, DYNAMO_STORAGE); // 设置存储类型为DynamoDB
    props.setProperty(DynamoConfig.TABLE_METADATA_NAMESPACE, ANY_METADATA_NAMESPACE); // 设置表元数据命名空间

    // Act
    DynamoConfig config = new DynamoConfig(new DatabaseConfig(props)); // 创建DynamoConfig实例以加载配置

    // Assert
    assertThat(config.getRegion()).isEqualTo(ANY_REGION); // 验证区域配置是否正确加载
    assertThat(config.getAccessKeyId()).isEqualTo(ANY_ACCESS_KEY_ID); // 验证访问密钥ID是否正确加载
    assertThat(config.getSecretAccessKey()).isEqualTo(ANY_SECRET_ACCESS_ID); // 验证秘密访问密钥是否正确加载
    assertThat(config.getMetadataNamespace()).isEqualTo(ANY_METADATA_NAMESPACE); // 验证元数据命名空间是否正确加载
  }
}