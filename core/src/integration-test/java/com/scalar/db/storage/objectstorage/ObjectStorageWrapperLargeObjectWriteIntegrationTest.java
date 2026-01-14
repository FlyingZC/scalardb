package com.scalar.db.storage.objectstorage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.storage.objectstorage.blobstorage.BlobStorageConfig;
import com.scalar.db.storage.objectstorage.cloudstorage.CloudStorageConfig;
import com.scalar.db.storage.objectstorage.s3.S3Config;
import java.util.Arrays;
import java.util.Optional;
import java.util.Properties;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class ObjectStorageWrapperLargeObjectWriteIntegrationTest { // 针对对象存储包装器的大对象写入集成测试类，用于验证不同存储后端（Blob Storage、Cloud Storage、S3）的大对象并行上传功能
  private static final Logger logger =
      LoggerFactory.getLogger(ObjectStorageWrapperLargeObjectWriteIntegrationTest.class); // 日志记录器，用于记录测试过程中的信息和警告

  private static final String TEST_NAME = "object_storage_wrapper_integration_test"; // 测试名称，用于标识测试环境
  private static final String TEST_KEY1 = "test-key1"; // 测试对象键1，用于标识第一个测试对象
  private static final String TEST_KEY2 = "test-key2"; // 测试对象键2，用于标识第二个测试对象
  private static final String TEST_KEY3 = "test-key3"; // 测试对象键3，用于标识第三个测试对象

  private String testObject1; // 测试对象1的内容，大小超过并行上传阈值
  private String testObject2; // 测试对象2的内容，大小超过并行上传阈值
  private String testObject3; // 测试对象3的内容，大小超过并行上传阈值

  private ObjectStorageWrapper wrapper; // 对象存储包装器实例，用于执行对象的增删改查操作

  @BeforeAll
  public void beforeAll() throws ObjectStorageWrapperException { // 在所有测试方法执行前初始化测试环境，包括配置属性、创建测试对象和包装器实例
    Properties properties = getProperties(TEST_NAME); // 获取测试配置属性
    long parallelUploadThresholdInBytes; // 并行上传阈值（字节），用于决定是否启用并行上传

    if (ObjectStorageEnv.isBlobStorage()) { // 判断当前存储环境是否为Azure Blob Storage
      // Minimum block size must be greater than or equal to 256KB for Blob Storage
      Long parallelUploadUnit = 256 * 1024L; // Blob Storage的最小块大小为256KB，设置为并行上传单元
      properties.setProperty( // 设置并行上传块大小配置
          BlobStorageConfig.PARALLEL_UPLOAD_BLOCK_SIZE_IN_BYTES,
          String.valueOf(parallelUploadUnit));
      properties.setProperty( // 设置并行上传阈值配置，阈值为块大小的2倍
          BlobStorageConfig.PARALLEL_UPLOAD_THRESHOLD_IN_BYTES,
          String.valueOf(parallelUploadUnit * 2));
      parallelUploadThresholdInBytes = parallelUploadUnit * 2; // 记录并行上传阈值
    } else if (ObjectStorageEnv.isCloudStorage()) { // 判断当前存储环境是否为Google Cloud Storage
      // Minimum block size must be greater than or equal to 256KB for Cloud Storage
      Long parallelUploadUnit = 256 * 1024L; // Cloud Storage的最小块大小为256KB，设置为并行上传单元
      properties.setProperty( // 设置并行上传块大小配置
          CloudStorageConfig.PARALLEL_UPLOAD_BLOCK_SIZE_IN_BYTES,
          String.valueOf(parallelUploadUnit));
      parallelUploadThresholdInBytes = parallelUploadUnit * 2; // 记录并行上传阈值，阈值为块大小的2倍
    } else if (ObjectStorageEnv.isS3()) { // 判断当前存储环境是否为AWS S3
      // Minimum part size must be greater than or equal to 5MB for S3
      Long parallelUploadUnit = 5 * 1024 * 1024L; // S3的最小分片大小为5MB，设置为并行上传单元
      properties.setProperty( // 设置并行上传块大小配置
          S3Config.PARALLEL_UPLOAD_BLOCK_SIZE_IN_BYTES, String.valueOf(parallelUploadUnit));
      properties.setProperty( // 设置并行上传阈值配置，阈值为块大小的2倍
          S3Config.PARALLEL_UPLOAD_THRESHOLD_IN_BYTES, String.valueOf(parallelUploadUnit * 2));
      parallelUploadThresholdInBytes = parallelUploadUnit * 2; // 记录并行上传阈值
    } else { // 如果当前存储环境不是支持的类型
      throw new AssertionError(); // 抛出断言错误，表示存储环境不支持
    }

    char[] charArray = new char[(int) parallelUploadThresholdInBytes + 1]; // 创建字符数组，大小为并行上传阈值+1，确保触发并行上传
    Arrays.fill(charArray, 'a'); // 用字符'a'填充数组
    testObject1 = new String(charArray); // 将字符数组转换为字符串作为测试对象1
    Arrays.fill(charArray, 'b'); // 用字符'b'填充数组
    testObject2 = new String(charArray); // 将字符数组转换为字符串作为测试对象2
    Arrays.fill(charArray, 'c'); // 用字符'c'填充数组
    testObject3 = new String(charArray); // 将字符数组转换为字符串作为测试对象3

    ObjectStorageConfig objectStorageConfig = // 创建对象存储配置对象
        ObjectStorageUtils.getObjectStorageConfig(new DatabaseConfig(properties)); // 从数据库配置中获取对象存储配置
    wrapper = ObjectStorageWrapperFactory.create(objectStorageConfig); // 使用工厂创建对象存储包装器实例

    createObjects(); // 创建测试对象
  }

  @AfterAll
  public void afterAll() { // 在所有测试方法执行后清理测试环境，包括删除测试对象和关闭包装器
    try {
      deleteObjects(); // 删除所有测试对象
    } catch (Exception e) { // 捕获删除对象时的异常
      logger.warn("Failed to delete objects", e); // 记录警告日志
    }

    try {
      if (wrapper != null) { // 检查包装器实例是否不为空
        wrapper.close(); // 关闭包装器，释放资源
      }
    } catch (Exception e) { // 捕获关闭包装器时的异常
      logger.warn("Failed to close wrapper", e); // 记录警告日志
    }
  }

  protected Properties getProperties(String testName) { // 获取测试配置属性的方法，根据测试名称返回配置
    return ObjectStorageEnv.getPropertiesWithPerformanceOptions(testName); // 从对象存储环境获取包含性能选项的配置属性
  }

  private void createObjects() throws ObjectStorageWrapperException { // 创建测试对象的私有方法
    wrapper.insert(TEST_KEY1, testObject1); // 使用包装器插入测试对象1
    wrapper.insert(TEST_KEY2, testObject2); // 使用包装器插入测试对象2
    wrapper.insert(TEST_KEY3, testObject3); // 使用包装器插入测试对象3
  }

  protected void deleteObjects() throws ObjectStorageWrapperException { // 删除测试对象的保护方法
    wrapper.delete(TEST_KEY1); // 使用包装器删除测试对象1
    wrapper.delete(TEST_KEY2); // 使用包装器删除测试对象2
    wrapper.delete(TEST_KEY3); // 使用包装器删除测试对象3
  }

  @Test
  public void insert_NewObjectKeyGiven_ShouldInsertObjectSuccessfully() throws Exception { // 测试插入新对象键时能成功插入对象
    // Arrange
    String objectKey = "new-object-key"; // 准备新的对象键
    String object = "new-object"; // 准备新的对象内容

    try {
      // Act
      wrapper.insert(objectKey, object); // 执行插入操作

      // Assert
      Optional<ObjectStorageWrapperResponse> response = wrapper.get(objectKey); // 获取插入的对象
      assertThat(response.isPresent()).isTrue(); // 验证响应存在
      assertThat(response.get().getPayload()).isEqualTo(object); // 验证对象内容正确
    } finally { // 无论测试成功或失败都执行清理
      wrapper.delete(objectKey); // 删除测试对象
    }
  }

  @Test
  public void insert_ExistingObjectKeyGiven_ShouldThrowPreconditionFailedException() { // 测试插入已存在的对象键时应抛出前置条件失败异常
    // Arrange

    // Act Assert
    assertThatCode(() -> wrapper.insert(TEST_KEY2, "another-object")) // 验证插入操作抛出异常
        .isInstanceOf(PreconditionFailedException.class); // 验证异常类型为前置条件失败异常
  }

  @Test
  public void update_ExistingObjectKeyGiven_ShouldUpdateObjectSuccessfully() throws Exception { // 测试更新已存在的对象键时能成功更新对象
    // Arrange
    String updatedObject = "updated-object2"; // 准备更新后的对象内容
    Optional<ObjectStorageWrapperResponse> response1 = wrapper.get(TEST_KEY2); // 获取当前对象
    assertThat(response1.isPresent()).isTrue(); // 验证对象存在
    String version = response1.get().getVersion(); // 获取对象的版本号

    try {
      // Act
      wrapper.update(TEST_KEY2, updatedObject, version); // 执行更新操作，使用正确的版本号

      // Assert
      Optional<ObjectStorageWrapperResponse> response2 = wrapper.get(TEST_KEY2); // 获取更新后的对象
      assertThat(response2.isPresent()).isTrue(); // 验证对象存在
      assertThat(response2.get().getPayload()).isEqualTo(updatedObject); // 验证对象内容已更新
    } finally { // 无论测试成功或失败都执行清理
      wrapper.delete(TEST_KEY2); // 删除测试对象
      wrapper.insert(TEST_KEY2, testObject2); // 重新插入原始测试对象，恢复初始状态
    }
  }

  @Test
  public void update_NonExistingObjectKeyGiven_ShouldThrowPreconditionFailedException() { // 测试更新不存在的对象键时应抛出前置条件失败异常
    // Arrange
    String objectKey = "non-existing-key"; // 准备不存在的对象键

    // Act Assert
    assertThatCode(() -> wrapper.update(objectKey, "some-object", "123456789")) // 验证更新操作抛出异常
        .isInstanceOf(PreconditionFailedException.class); // 验证异常类型为前置条件失败异常
  }

  @Test
  public void update_WrongVersionGiven_ShouldThrowPreconditionFailedException() { // 测试使用错误的版本号更新对象时应抛出前置条件失败异常
    // Arrange
    String wrongVersion = "123456789"; // 准备错误的版本号

    // Act Assert
    assertThatCode(() -> wrapper.update(TEST_KEY2, "another-object", wrongVersion)) // 验证更新操作抛出异常
        .isInstanceOf(PreconditionFailedException.class); // 验证异常类型为前置条件失败异常
  }
}