package com.scalar.db.storage.objectstorage.cloudstorage; // 云存储配置测试类的包声明，用于测试CloudStorageConfig配置类的各种场景

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于断言测试结果
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ的异常断言方法，用于验证异常抛出

import com.scalar.db.config.DatabaseConfig; // 导入ScalarDB数据库配置类，用于构建配置对象
import java.util.Properties; // 导入Java Properties类，用于存储键值对配置
import org.junit.jupiter.api.Test; // 导入JUnit 5的Test注解，标记测试方法

public class CloudStorageConfigTest { // CloudStorageConfig配置类的单元测试类，用于验证配置加载逻辑的正确性
  private static final String ANY_PROJECT_ID = "any_project_id"; // 测试用的任意项目ID常量，模拟云存储的项目标识
  private static final String ANY_PASSWORD = "any_password"; // 测试用的任意密码常量，模拟云存储的访问凭证
  private static final String ANY_BUCKET = "bucket"; // 测试用的任意存储桶名称常量，模拟云存储的存储桶
  private static final String ANY_CONTACT_POINT = ANY_BUCKET; // 测试用的任意连接点常量，复用存储桶名称作为连接点
  private static final String CloudStorage_STORAGE = "cloud-storage"; // 云存储类型的标识常量，用于指定存储类型为云存储
  private static final String ANY_TABLE_METADATA_NAMESPACE = "any_namespace"; // 测试用的任意表元数据命名空间常量
  private static final String ANY_PARALLEL_UPLOAD_BLOCK_SIZE_IN_BYTES = "5242880"; // 测试用的并行上传块大小常量，单位为字节，值为5MB

  @Test // 标记该方法是JUnit测试方法
  public void constructor_AllPropertiesGiven_ShouldLoadProperly() { // 测试方法：验证当提供所有属性时，配置对象能正确加载所有配置项
    // Arrange // 准备阶段：设置测试所需的属性值
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_CONTACT_POINT); // 设置连接点属性，即存储桶名称
    props.setProperty(DatabaseConfig.USERNAME, ANY_PROJECT_ID); // 设置用户名属性，即项目ID
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置密码属性，即访问凭证
    props.setProperty(DatabaseConfig.STORAGE, CloudStorage_STORAGE); // 设置存储类型属性为云存储
    props.setProperty(DatabaseConfig.SYSTEM_NAMESPACE_NAME, ANY_TABLE_METADATA_NAMESPACE); // 设置系统命名空间属性，用于存储表元数据
    props.setProperty( // 设置并行上传块大小属性，用于优化大文件上传性能
        CloudStorageConfig.PARALLEL_UPLOAD_BLOCK_SIZE_IN_BYTES, // 配置项键名：并行上传块大小
        ANY_PARALLEL_UPLOAD_BLOCK_SIZE_IN_BYTES); // 配置项值：5MB

    // Act // 执行阶段：使用配置属性创建CloudStorageConfig对象
    CloudStorageConfig config = new CloudStorageConfig(new DatabaseConfig(props)); // 通过DatabaseConfig创建CloudStorageConfig实例

    // Assert // 断言阶段：验证配置对象中的各个属性值是否正确加载
    assertThat(config.getProjectId()).isEqualTo(ANY_PROJECT_ID); // 断言项目ID是否正确
    assertThat(config.getBucket()).isEqualTo(ANY_BUCKET); // 断言存储桶名称是否正确
    assertThat(config.getPassword()).isEqualTo(ANY_PASSWORD); // 断言密码是否正确
    assertThat(config.getMetadataNamespace()).isEqualTo(ANY_TABLE_METADATA_NAMESPACE); // 断言元数据命名空间是否正确
    assertThat(config.getParallelUploadBlockSizeInBytes()).isNotEmpty(); // 断言并行上传块大小是否已设置（非空）
    assertThat(config.getParallelUploadBlockSizeInBytes().get()).isEqualTo(5242880); // 断言并行上传块大小的值是否为5242880字节
  }

  @Test // 标记该方法是JUnit测试方法
  public void constructor_PropertiesWithoutNonMandatoryOptionsGiven_ShouldLoadProperly() { // 测试方法：验证当不提供非必需配置项时，配置对象能正确加载并使用默认值
    // Arrange // 准备阶段：仅设置必需的属性值
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_CONTACT_POINT); // 设置连接点属性
    props.setProperty(DatabaseConfig.USERNAME, ANY_PROJECT_ID); // 设置用户名属性
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置密码属性
    props.setProperty(DatabaseConfig.STORAGE, CloudStorage_STORAGE); // 设置存储类型属性

    // Act // 执行阶段：创建配置对象
    CloudStorageConfig config = new CloudStorageConfig(new DatabaseConfig(props)); // 通过DatabaseConfig创建CloudStorageConfig实例

    // Assert // 断言阶段：验证配置对象使用默认值的情况
    assertThat(config.getProjectId()).isEqualTo(ANY_PROJECT_ID); // 断言项目ID是否正确
    assertThat(config.getBucket()).isEqualTo(ANY_BUCKET); // 断言存储桶名称是否正确
    assertThat(config.getPassword()).isEqualTo(ANY_PASSWORD); // 断言密码是否正确
    assertThat(config.getMetadataNamespace()) // 断言元数据命名空间是否使用了默认值
        .isEqualTo(DatabaseConfig.DEFAULT_SYSTEM_NAMESPACE_NAME); // 验证是否等于默认的系统命名空间名称
    assertThat(config.getParallelUploadBlockSizeInBytes()).isEmpty(); // 断言并行上传块大小是否为空（未设置）
  }

  @Test // 标记该方法是JUnit测试方法
  public void constructor_WithoutStorage_ShouldThrowIllegalArgumentException() { // 测试方法：验证当缺少storage属性时，构造函数应抛出IllegalArgumentException异常
    // Arrange // 准备阶段：仅设置连接点属性，不设置storage属性
    Properties props = new Properties(); // 创建Properties对象
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_CONTACT_POINT); // 仅设置连接点属性

    // Act Assert // 执行并断言阶段：验证是否抛出预期的异常
    assertThatThrownBy(() -> new CloudStorageConfig(new DatabaseConfig(props))) // 断言创建配置对象时会抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为IllegalArgumentException
  }

  @Test // 标记该方法是JUnit测试方法
  public void
      constructor_PropertiesWithEmptyContactPointsGiven_ShouldThrowIllegalArgumentException() { // 测试方法：验证当连接点属性为空字符串时，构造函数应抛出IllegalArgumentException异常
    // Arrange // 准备阶段：设置连接点为空字符串
    Properties props = new Properties(); // 创建Properties对象
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ""); // 设置连接点属性为空字符串
    props.setProperty(DatabaseConfig.STORAGE, CloudStorage_STORAGE); // 设置存储类型属性

    // Act Assert // 执行并断言阶段：验证是否抛出预期的异常
    assertThatThrownBy(() -> new CloudStorageConfig(new DatabaseConfig(props))) // 断言创建配置对象时会抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型为IllegalArgumentException
  }
} // 类结束标记
