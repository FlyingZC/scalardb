package com.scalar.db.storage.objectstorage.s3;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.scalar.db.config.DatabaseConfig;
import java.util.Properties;
import org.junit.jupiter.api.Test;

public class S3ConfigTest { // S3配置测试类，用于验证S3存储配置的正确性，包括必需参数、可选参数以及异常情况的处理
  private static final String ANY_USERNAME = "any_user"; // 测试用的任意用户名常量
  private static final String ANY_PASSWORD = "any_password"; // 测试用的任意密码常量
  private static final String ANY_REGION = "us-west-2"; // 测试用的任意AWS区域常量
  private static final String ANY_BUCKET = "bucket"; // 测试用的任意S3存储桶名称常量
  private static final String ANY_CONTACT_POINT = ANY_REGION + "/" + ANY_BUCKET; // 组合的连接点字符串，格式为区域/存储桶
  private static final String S3_STORAGE = "s3"; // S3存储类型的标识符
  private static final String ANY_TABLE_METADATA_NAMESPACE = "any_namespace"; // 测试用的任意表元数据命名空间常量
  private static final String ANY_PARALLEL_UPLOAD_BLOCK_SIZE_IN_BYTES = "5242880"; // 测试用的并行上传块大小常量，值为5MB
  private static final String ANY_PARALLEL_UPLOAD_MAX_PARALLELISM = "4"; // 测试用的并行上传最大并行度常量
  private static final String ANY_PARALLEL_UPLOAD_THRESHOLD_IN_BYTES = "10485760"; // 测试用的并行上传阈值常量，值为10MB
  private static final String ANY_REQUEST_TIMEOUT_IN_SECONDS = "30"; // 测试用的请求超时时间常量，单位为秒

  @Test
  public void constructor_AllPropertiesGiven_ShouldLoadProperly() { // 测试方法：验证当提供所有属性时，S3Config构造函数能够正确加载配置
    // Arrange
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_CONTACT_POINT); // 设置连接点属性，包含区域和存储桶信息
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置用户名属性
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置密码属性
    props.setProperty(DatabaseConfig.STORAGE, S3_STORAGE); // 设置存储类型为S3
    props.setProperty(DatabaseConfig.SYSTEM_NAMESPACE_NAME, ANY_TABLE_METADATA_NAMESPACE); // 设置系统命名空间名称
    props.setProperty(
        S3Config.PARALLEL_UPLOAD_BLOCK_SIZE_IN_BYTES, ANY_PARALLEL_UPLOAD_BLOCK_SIZE_IN_BYTES); // 设置并行上传块大小属性
    props.setProperty(
        S3Config.PARALLEL_UPLOAD_MAX_PARALLELISM, ANY_PARALLEL_UPLOAD_MAX_PARALLELISM); // 设置并行上传最大并行度属性
    props.setProperty(
        S3Config.PARALLEL_UPLOAD_THRESHOLD_IN_BYTES, ANY_PARALLEL_UPLOAD_THRESHOLD_IN_BYTES); // 设置并行上传阈值属性
    props.setProperty(S3Config.REQUEST_TIMEOUT_IN_SECONDS, ANY_REQUEST_TIMEOUT_IN_SECONDS); // 设置请求超时时间属性

    // Act
    S3Config config = new S3Config(new DatabaseConfig(props)); // 使用DatabaseConfig包装Properties对象，创建S3Config实例

    // Assert
    assertThat(config.getRegion()).isEqualTo(ANY_REGION); // 验证获取的区域与期望值一致
    assertThat(config.getBucket()).isEqualTo(ANY_BUCKET); // 验证获取的存储桶名称与期望值一致
    assertThat(config.getUsername()).isEqualTo(ANY_USERNAME); // 验证获取的用户名与期望值一致
    assertThat(config.getPassword()).isEqualTo(ANY_PASSWORD); // 验证获取的密码与期望值一致
    assertThat(config.getMetadataNamespace()).isEqualTo(ANY_TABLE_METADATA_NAMESPACE); // 验证获取的元数据命名空间与期望值一致
    assertThat(config.getParallelUploadBlockSizeInBytes()).isNotEmpty(); // 验证并行上传块大小Optional不为空
    assertThat(config.getParallelUploadBlockSizeInBytes().get()).isEqualTo(5242880); // 验证并行上传块大小值正确
    assertThat(config.getParallelUploadMaxParallelism()).isNotEmpty(); // 验证并行上传最大并行度Optional不为空
    assertThat(config.getParallelUploadMaxParallelism().get()).isEqualTo(4); // 验证并行上传最大并行度值正确
    assertThat(config.getParallelUploadThresholdInBytes()).isNotEmpty(); // 验证并行上传阈值Optional不为空
    assertThat(config.getParallelUploadThresholdInBytes().get()).isEqualTo(10485760); // 验证并行上传阈值值正确
    assertThat(config.getRequestTimeoutInSeconds()).isNotEmpty(); // 验证请求超时时间Optional不为空
    assertThat(config.getRequestTimeoutInSeconds().get()).isEqualTo(30); // 验证请求超时时间值正确
  }

  @Test
  public void constructor_PropertiesWithoutNonMandatoryOptionsGiven_ShouldLoadProperly() { // 测试方法：验证当只提供必需属性时，S3Config构造函数能够正确加载配置，可选属性应为空
    // Arrange
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_CONTACT_POINT); // 设置连接点属性，包含区域和存储桶信息
    props.setProperty(DatabaseConfig.STORAGE, S3_STORAGE); // 设置存储类型为S3
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置用户名属性
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置密码属性

    // Act
    S3Config config = new S3Config(new DatabaseConfig(props)); // 使用DatabaseConfig包装Properties对象，创建S3Config实例

    // Assert
    assertThat(config.getRegion()).isEqualTo(ANY_REGION); // 验证获取的区域与期望值一致
    assertThat(config.getBucket()).isEqualTo(ANY_BUCKET); // 验证获取的存储桶名称与期望值一致
    assertThat(config.getUsername()).isEqualTo(ANY_USERNAME); // 验证获取的用户名与期望值一致
    assertThat(config.getPassword()).isEqualTo(ANY_PASSWORD); // 验证获取的密码与期望值一致
    assertThat(config.getMetadataNamespace())
        .isEqualTo(DatabaseConfig.DEFAULT_SYSTEM_NAMESPACE_NAME); // 验证元数据命名空间使用默认值
    assertThat(config.getParallelUploadBlockSizeInBytes()).isEmpty(); // 验证并行上传块大小Optional为空（未设置）
    assertThat(config.getParallelUploadMaxParallelism()).isEmpty(); // 验证并行上传最大并行度Optional为空（未设置）
    assertThat(config.getParallelUploadThresholdInBytes()).isEmpty(); // 验证并行上传阈值Optional为空（未设置）
    assertThat(config.getRequestTimeoutInSeconds()).isEmpty(); // 验证请求超时时间Optional为空（未设置）
  }

  @Test
  public void constructor_WithoutStorage_ShouldThrowIllegalArgumentException() { // 测试方法：验证当未提供存储类型时，S3Config构造函数应抛出IllegalArgumentException异常
    // Arrange
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_CONTACT_POINT); // 设置连接点属性，但未设置存储类型

    // Act Assert
    assertThatThrownBy(() -> new S3Config(new DatabaseConfig(props))) // 验证创建S3Config实例时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型为IllegalArgumentException
  }

  @Test
  public void
      constructor_PropertiesWithEmptyContactPointsGiven_ShouldThrowIllegalArgumentException() { // 测试方法：验证当连接点为空字符串时，S3Config构造函数应抛出IllegalArgumentException异常
    // Arrange
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ""); // 设置连接点属性为空字符串
    props.setProperty(DatabaseConfig.STORAGE, S3_STORAGE); // 设置存储类型为S3

    // Act Assert
    assertThatThrownBy(() -> new S3Config(new DatabaseConfig(props))) // 验证创建S3Config实例时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型为IllegalArgumentException
  }
}