package com.scalar.db.storage.objectstorage.blobstorage; // BlobStorage配置类的单元测试包，用于验证Blob存储配置的各项功能

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于编写可读性强的断言
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ的异常断言方法，用于验证异常抛出

import com.scalar.db.config.DatabaseConfig; // 导入ScalarDB的数据库配置类，用于包装底层配置属性
import java.util.Properties; // 导入Java标准库的Properties类，用于存储键值对配置
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，用于标记测试方法

public class BlobStorageConfigTest { // BlobStorageConfig配置类的单元测试类，用于验证配置加载、属性解析和异常处理等功能
  private static final String ANY_USERNAME = "any_user"; // 测试用的任意用户名常量，用于模拟配置中的用户名
  private static final String ANY_PASSWORD = "any_password"; // 测试用的任意密码常量，用于模拟配置中的密码
  private static final String ANY_BUCKET = "bucket"; // 测试用的任意存储桶名称常量，用于模拟Blob存储的桶名
  private static final String ANY_ENDPOINT = "http://localhost:10000/" + ANY_USERNAME; // 测试用的任意端点URL，由本地主机地址和用户名组成
  private static final String ANY_CONTACT_POINT = ANY_ENDPOINT + "/" + ANY_BUCKET; // 测试用的任意连接点，由端点和桶名组合而成
  private static final String BLOB_STORAGE = "blob-storage"; // Blob存储类型的标识符，用于指定存储类型为blob-storage
  private static final String ANY_TABLE_METADATA_NAMESPACE = "any_namespace"; // 测试用的任意表元数据命名空间，用于存储元数据的命名空间
  private static final String ANY_PARALLEL_UPLOAD_BLOCK_SIZE_IN_BYTES = "5242880"; // 并行上传块大小的测试值，设置为5MB（5242880字节），用于分块上传
  private static final String ANY_PARALLEL_UPLOAD_MAX_PARALLELISM = "4"; // 并行上传最大并行度的测试值，设置为4，表示最多同时上传4个块
  private static final String ANY_PARALLEL_UPLOAD_THRESHOLD_IN_BYTES = "10485760"; // 并行上传阈值大小的测试值，设置为10MB（10485760字节），超过此大小才启用并行上传
  private static final String ANY_REQUEST_TIMEOUT_IN_SECONDS = "30"; // 请求超时时间的测试值，设置为30秒，用于控制Blob存储操作的超时

  @Test // 使用JUnit5的Test注解标记此方法为测试方法
  public void constructor_AllPropertiesGiven_ShouldLoadProperly() { // 测试方法：验证当提供所有属性时，构造函数能否正确加载配置
    // Arrange // 测试准备阶段：设置测试所需的属性和配置
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_CONTACT_POINT); // 设置连接点属性，用于指定Blob存储的访问地址
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置用户名属性，用于身份验证
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置密码属性，用于身份验证
    props.setProperty(DatabaseConfig.STORAGE, BLOB_STORAGE); // 设置存储类型属性，指定使用blob-storage存储
    props.setProperty(DatabaseConfig.SYSTEM_NAMESPACE_NAME, ANY_TABLE_METADATA_NAMESPACE); // 设置系统命名空间属性，用于存储表元数据
    props.setProperty( // 设置并行上传块大小属性，控制分块上传时每个块的大小
        BlobStorageConfig.PARALLEL_UPLOAD_BLOCK_SIZE_IN_BYTES, // 配置键名：并行上传块大小（字节）
        ANY_PARALLEL_UPLOAD_BLOCK_SIZE_IN_BYTES); // 配置值：5MB
    props.setProperty( // 设置并行上传最大并行度属性，控制同时上传的块数
        BlobStorageConfig.PARALLEL_UPLOAD_MAX_PARALLELISM, ANY_PARALLEL_UPLOAD_MAX_PARALLELISM); // 配置键和值：最大并行度为4
    props.setProperty( // 设置并行上传阈值属性，超过此大小才启用并行上传
        BlobStorageConfig.PARALLEL_UPLOAD_THRESHOLD_IN_BYTES, // 配置键名：并行上传阈值（字节）
        ANY_PARALLEL_UPLOAD_THRESHOLD_IN_BYTES); // 配置值：10MB
    props.setProperty(BlobStorageConfig.REQUEST_TIMEOUT_IN_SECONDS, ANY_REQUEST_TIMEOUT_IN_SECONDS); // 设置请求超时属性，控制操作超时时间

    // Act // 测试执行阶段：创建BlobStorageConfig实例
    BlobStorageConfig config = new BlobStorageConfig(new DatabaseConfig(props)); // 使用DatabaseConfig包装Properties，创建BlobStorageConfig配置对象

    // Assert // 测试断言阶段：验证配置对象是否正确加载了所有属性
    assertThat(config.getEndpoint()).isEqualTo(ANY_ENDPOINT); // 断言：验证端点URL是否正确解析和加载
    assertThat(config.getUsername()).isEqualTo(ANY_USERNAME); // 断言：验证用户名是否正确加载
    assertThat(config.getPassword()).isEqualTo(ANY_PASSWORD); // 断言：验证密码是否正确加载
    assertThat(config.getBucket()).isEqualTo(ANY_BUCKET); // 断言：验证存储桶名称是否正确解析
    assertThat(config.getMetadataNamespace()).isEqualTo(ANY_TABLE_METADATA_NAMESPACE); // 断言：验证元数据命名空间是否正确加载
    assertThat(config.getParallelUploadBlockSizeInBytes()).isNotEmpty(); // 断言：验证并行上传块大小配置是否存在（非空Optional）
    assertThat(config.getParallelUploadBlockSizeInBytes().get()).isEqualTo(5242880); // 断言：验证并行上传块大小值是否为5242880（5MB）
    assertThat(config.getParallelUploadMaxParallelism()).isNotEmpty(); // 断言：验证并行上传最大并行度配置是否存在（非空Optional）
    assertThat(config.getParallelUploadMaxParallelism().get()).isEqualTo(4); // 断言：验证并行上传最大并行度值是否为4
    assertThat(config.getParallelUploadThresholdInBytes()).isNotEmpty(); // 断言：验证并行上传阈值配置是否存在（非空Optional）
    assertThat(config.getParallelUploadThresholdInBytes().get()).isEqualTo(10485760); // 断言：验证并行上传阈值是否为10485760（10MB）
    assertThat(config.getRequestTimeoutInSeconds()).isNotEmpty(); // 断言：验证请求超时配置是否存在（非空Optional）
    assertThat(config.getRequestTimeoutInSeconds().get()).isEqualTo(30); // 断言：验证请求超时值是否为30秒
  }

  @Test // 使用JUnit5的Test注解标记此方法为测试方法
  public void constructor_PropertiesWithoutNonMandatoryOptionsGiven_ShouldLoadProperly() { // 测试方法：验证当只提供必需属性时，构造函数能否正确加载配置，非必需属性使用默认值
    // Arrange // 测试准备阶段：只设置必需的配置属性
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_CONTACT_POINT); // 设置连接点属性（必需）
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置用户名属性（必需）
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置密码属性（必需）
    props.setProperty(DatabaseConfig.STORAGE, BLOB_STORAGE); // 设置存储类型属性（必需）

    // Act // 测试执行阶段：创建BlobStorageConfig实例
    BlobStorageConfig config = new BlobStorageConfig(new DatabaseConfig(props)); // 使用DatabaseConfig包装Properties，创建BlobStorageConfig配置对象

    // Assert // 测试断言阶段：验证必需属性正确加载，非必需属性使用默认值或为空
    assertThat(config.getEndpoint()).isEqualTo(ANY_ENDPOINT); // 断言：验证端点URL是否正确解析
    assertThat(config.getUsername()).isEqualTo(ANY_USERNAME); // 断言：验证用户名是否正确加载
    assertThat(config.getPassword()).isEqualTo(ANY_PASSWORD); // 断言：验证密码是否正确加载
    assertThat(config.getBucket()).isEqualTo(ANY_BUCKET); // 断言：验证存储桶名称是否正确解析
    assertThat(config.getMetadataNamespace()) // 断言：验证元数据命名空间是否使用默认值
        .isEqualTo(DatabaseConfig.DEFAULT_SYSTEM_NAMESPACE_NAME); // 预期值为系统默认命名空间名称
    assertThat(config.getParallelUploadBlockSizeInBytes()).isEmpty(); // 断言：验证并行上传块大小配置为空（未设置时返回空Optional）
    assertThat(config.getParallelUploadMaxParallelism()).isEmpty(); // 断言：验证并行上传最大并行度配置为空（未设置时返回空Optional）
    assertThat(config.getParallelUploadThresholdInBytes()).isEmpty(); // 断言：验证并行上传阈值配置为空（未设置时返回空Optional）
    assertThat(config.getRequestTimeoutInSeconds()).isEmpty(); // 断言：验证请求超时配置为空（未设置时返回空Optional）
  }

  @Test // 使用JUnit5的Test注解标记此方法为测试方法
  public void constructor_WithoutStorage_ShouldThrowIllegalArgumentException() { // 测试方法：验证当缺少storage属性时，构造函数应抛出IllegalArgumentException异常
    // Arrange // 测试准备阶段：设置必需属性但故意不设置storage属性
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, ANY_CONTACT_POINT); // 设置连接点属性
    props.setProperty(DatabaseConfig.USERNAME, ANY_USERNAME); // 设置用户名属性
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置密码属性
    // 故意不设置DatabaseConfig.STORAGE属性，以触发异常

    // Act Assert // 测试执行和断言阶段：验证构造函数抛出IllegalArgumentException
    assertThatThrownBy(() -> new BlobStorageConfig(new DatabaseConfig(props))) // 使用AssertJ验证lambda表达式抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言：抛出的异常类型为IllegalArgumentException
  }

  @Test // 使用JUnit5的Test注解标记此方法为测试方法
  public void
      constructor_PropertiesWithEmptyContactPointsGiven_ShouldThrowIllegalArgumentException() { // 测试方法：验证当连接点为空时，构造函数应抛出IllegalArgumentException异常
    // Arrange // 测试准备阶段：故意不设置连接点属性（模拟空连接点）
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.PASSWORD, ANY_PASSWORD); // 设置密码属性
    props.setProperty(DatabaseConfig.STORAGE, BLOB_STORAGE); // 设置存储类型属性
    // 故意不设置DatabaseConfig.CONTACT_POINTS属性，以触发异常

    // Act // 测试执行阶段：验证构造函数抛出IllegalArgumentException
    assertThatThrownBy(() -> new BlobStorageConfig(new DatabaseConfig(props))) // 使用AssertJ验证lambda表达式抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言：抛出的异常类型为IllegalArgumentException
  }
} // BlobStorageConfigTest类结束，所有测试方法已完成定义
