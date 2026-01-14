package com.scalar.db.storage.cassandra;

import static org.assertj.core.api.Assertions.assertThat;

import com.scalar.db.config.DatabaseConfig;
import java.util.Properties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockitoAnnotations;

public class CassandraConfigTest { // CassandraConfig配置类的单元测试类，用于测试Cassandra存储配置的加载和解析逻辑
  private static final String ANY_METADATA_NAMESPACE = "any_namespace"; // 测试用常量，表示任意元数据命名空间的名称

  @BeforeEach
  public void setUp() throws Exception { // 每个测试方法执行前的初始化方法，用于设置测试环境
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解并关闭Mock对象，确保每个测试的隔离性
  }

  @Test
  public void constructor_MetadataNamespaceGiven_ShouldLoadProperly() { // 测试方法：验证当指定元数据命名空间时，CassandraConfig能正确加载配置
    // Arrange
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.SYSTEM_NAMESPACE_NAME, ANY_METADATA_NAMESPACE); // 设置系统命名空间名称配置项为测试用的命名空间

    // Act
    CassandraConfig config = new CassandraConfig(new DatabaseConfig(props)); // 使用配置属性创建DatabaseConfig对象，再创建CassandraConfig实例

    // Assert
    assertThat(config.getMetadataKeyspace()).isEqualTo(ANY_METADATA_NAMESPACE); // 断言验证CassandraConfig获取的元数据Keyspace与设置的命名空间一致
  }

  @Test
  public void constructor_WithNoPropertiesGiven_ShouldLoadProperly() { // 测试方法：验证当未提供配置属性时，CassandraConfig能正确加载默认配置
    // Arrange
    Properties props = new Properties(); // 创建空的Properties对象，不设置任何配置属性

    // Act
    CassandraConfig config = new CassandraConfig(new DatabaseConfig(props)); // 使用空配置创建DatabaseConfig对象，再创建CassandraConfig实例

    // Assert
    assertThat(config.getMetadataKeyspace()) // 断言验证CassandraConfig获取的元数据Keyspace
        .isEqualTo(DatabaseConfig.DEFAULT_SYSTEM_NAMESPACE_NAME); // 与DatabaseConfig中定义的默认系统命名空间名称一致
  }
}
