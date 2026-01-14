package com.scalar.db.storage.objectstorage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.scalar.db.config.DatabaseConfig;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@TestInstance(TestInstance.Lifecycle.PER_CLASS) // 设置测试生命周期为PER_CLASS，使测试实例在所有测试方法之间共享
public class ObjectStorageWrapperIntegrationTest { // ObjectStorageWrapper集成测试类，用于测试对象存储包装器的核心功能，包括增删改查、批量操作等
  private static final Logger logger = // 日志记录器，用于记录测试过程中的警告和错误信息
      LoggerFactory.getLogger(ObjectStorageWrapperIntegrationTest.class); // 获取当前类的日志记录器实例

  private static final String TEST_NAME = "object_storage_wrapper_integration_test"; // 测试名称常量，用于标识测试配置
  private static final String TEST_KEY1 = "test-key1"; // 测试键1常量，用于测试对象的存储键
  private static final String TEST_KEY2 = "test-key2"; // 测试键2常量，用于测试对象的存储键
  private static final String TEST_KEY3 = "test-key3"; // 测试键3常量，用于测试对象的存储键
  private static final String TEST_KEY_PREFIX = "test-key"; // 测试键前缀常量，用于批量查询和删除操作
  private static final String TEST_OBJECT1 = "test-object1"; // 测试对象1常量，用于测试存储的对象内容
  private static final String TEST_OBJECT2 = "test-object2"; // 测试对象2常量，用于测试存储的对象内容
  private static final String TEST_OBJECT3 = "test-object3"; // 测试对象3常量，用于测试存储的对象内容
  private static final int BLOB_STORAGE_LIST_MAX_KEYS = 5000; // Blob存储列表最大键数常量，用于测试分页查询功能
  private static final int CLOUD_STORAGE_LIST_MAX_KEYS = 1000; // 云存储列表最大键数常量，用于测试分页查询功能
  private static final int S3_LIST_MAX_KEYS = 1000; // S3存储列表最大键数常量，用于测试分页查询功能

  private ObjectStorageWrapper wrapper; // 对象存储包装器实例，用于执行所有对象存储操作
  private int listMaxKeys; // 列表最大键数，根据存储类型动态设置，用于测试超出限制的批量操作

  @BeforeAll // 在所有测试方法执行前执行一次的初始化方法
  public void beforeAll() throws ObjectStorageWrapperException { // 测试前初始化方法，创建wrapper实例和测试数据
    Properties properties = getProperties(TEST_NAME); // 获取测试配置属性
    ObjectStorageConfig objectStorageConfig = // 创建对象存储配置对象
        ObjectStorageUtils.getObjectStorageConfig(new DatabaseConfig(properties)); // 从数据库配置中提取对象存储配置
    wrapper = ObjectStorageWrapperFactory.create(objectStorageConfig); // 使用工厂创建对象存储包装器实例
    createObjects(); // 创建测试用的对象数据

    if (ObjectStorageEnv.isBlobStorage()) { // 判断当前环境是否为Blob存储
      listMaxKeys = BLOB_STORAGE_LIST_MAX_KEYS; // 设置列表最大键数为Blob存储的限制值
    } else if (ObjectStorageEnv.isCloudStorage()) { // 判断当前环境是否为云存储
      listMaxKeys = CLOUD_STORAGE_LIST_MAX_KEYS; // 设置列表最大键数为云存储的限制值
    } else if (ObjectStorageEnv.isS3()) { // 判断当前环境是否为S3存储
      listMaxKeys = S3_LIST_MAX_KEYS; // 设置列表最大键数为S3存储的限制值
    } else { // 如果不是以上任何一种存储类型
      throw new AssertionError(); // 抛出断言错误，表示未知的存储类型
    }
  }

  @AfterAll // 在所有测试方法执行后执行一次的清理方法
  public void afterAll() { // 测试后清理方法，删除测试数据并关闭wrapper
    try { // 尝试执行清理操作
      deleteObjects(); // 删除所有测试对象
    } catch (Exception e) { // 捕获异常
      logger.warn("Failed to delete objects", e); // 记录删除对象失败的警告日志
    }

    try { // 尝试关闭wrapper
      if (wrapper != null) { // 检查wrapper是否不为null
        wrapper.close(); // 关闭对象存储包装器，释放资源
      }
    } catch (Exception e) { // 捕获异常
      logger.warn("Failed to close wrapper", e); // 记录关闭wrapper失败的警告日志
    }
  }

  protected Properties getProperties(String testName) { // 获取测试配置属性的方法
    return ObjectStorageEnv.getProperties(testName); // 从对象存储环境获取指定测试名的配置属性
  }

  private void createObjects() throws ObjectStorageWrapperException { // 创建测试对象的方法
    wrapper.insert(TEST_KEY1, TEST_OBJECT1); // 插入测试对象1
    wrapper.insert(TEST_KEY2, TEST_OBJECT2); // 插入测试对象2
    wrapper.insert(TEST_KEY3, TEST_OBJECT3); // 插入测试对象3
  }

  protected void deleteObjects() throws ObjectStorageWrapperException { // 删除测试对象的方法
    wrapper.delete(TEST_KEY1); // 删除测试对象1
    wrapper.delete(TEST_KEY2); // 删除测试对象2
    wrapper.delete(TEST_KEY3); // 删除测试对象3
  }

  @Test // 标记为测试方法
  public void get_ExistingObjectKeyGiven_ShouldReturnCorrectObject() throws Exception { // 测试获取已存在对象的场景
    // Arrange // 准备阶段

    // Act // 执行阶段
    Optional<ObjectStorageWrapperResponse> response = wrapper.get(TEST_KEY1); // 使用测试键1获取对象

    // Assert // 断言阶段
    assertThat(response.isPresent()).isTrue(); // 验证响应存在，即对象被成功获取
    assertThat(response.get().getPayload()).isEqualTo(TEST_OBJECT1); // 验证获取的对象内容与预期一致
  }

  @Test // 标记为测试方法
  public void get_NonExistingObjectKeyGiven_ShouldReturnEmptyOptional() throws Exception { // 测试获取不存在对象的场景
    // Arrange // 准备阶段

    // Act // 执行阶段
    Optional<ObjectStorageWrapperResponse> response = wrapper.get("non-existing-key"); // 使用不存在的键获取对象

    // Assert // 断言阶段
    assertThat(response.isPresent()).isFalse(); // 验证响应为空，即对象不存在
  }

  @Test // 标记为测试方法
  public void insert_NewObjectKeyGiven_ShouldInsertObjectSuccessfully() throws Exception { // 测试插入新对象的场景
    // Arrange // 准备阶段
    String objectKey = "new-object-key"; // 定义新的对象键
    String object = "new-object"; // 定义新的对象内容

    try { // 使用try-finally确保测试后清理
      // Act // 执行阶段
      wrapper.insert(objectKey, object); // 插入新对象

      // Assert // 断言阶段
      Optional<ObjectStorageWrapperResponse> response = wrapper.get(objectKey); // 获取刚插入的对象
      assertThat(response.isPresent()).isTrue(); // 验证对象存在
      assertThat(response.get().getPayload()).isEqualTo(object); // 验证对象内容与预期一致
    } finally { // 无论测试成功或失败都执行
      wrapper.delete(objectKey); // 删除测试对象，清理测试数据
    }
  }

  @Test // 标记为测试方法
  public void insert_ExistingObjectKeyGiven_ShouldThrowPreconditionFailedException() { // 测试插入已存在对象的场景
    // Arrange // 准备阶段

    // Act Assert // 执行并断言阶段
    assertThatCode(() -> wrapper.insert(TEST_KEY2, "another-object")) // 验证插入已存在键会抛出异常
        .isInstanceOf(PreconditionFailedException.class); // 断言抛出的是前置条件失败异常
  }

  @Test // 标记为测试方法
  public void update_ExistingObjectKeyGiven_ShouldUpdateObjectSuccessfully() throws Exception { // 测试更新已存在对象的场景
    // Arrange // 准备阶段
    String updatedObject = "updated-object2"; // 定义更新后的对象内容
    Optional<ObjectStorageWrapperResponse> response1 = wrapper.get(TEST_KEY2); // 获取当前对象
    assertThat(response1.isPresent()).isTrue(); // 验证对象存在
    String version = response1.get().getVersion(); // 获取当前对象的版本号

    try { // 使用try-finally确保测试后恢复数据
      // Act // 执行阶段
      wrapper.update(TEST_KEY2, updatedObject, version); // 使用版本号更新对象

      // Assert // 断言阶段
      Optional<ObjectStorageWrapperResponse> response2 = wrapper.get(TEST_KEY2); // 获取更新后的对象
      assertThat(response2.isPresent()).isTrue(); // 验证对象存在
      assertThat(response2.get().getPayload()).isEqualTo(updatedObject); // 验证对象内容已更新
    } finally { // 无论测试成功或失败都执行
      wrapper.delete(TEST_KEY2); // 删除对象
      wrapper.insert(TEST_KEY2, TEST_OBJECT2); // 重新插入原始对象，恢复测试数据
    }
  }

  @Test // 标记为测试方法
  public void update_NonExistingObjectKeyGiven_ShouldThrowPreconditionFailedException() { // 测试更新不存在对象的场景
    // Arrange // 准备阶段
    String objectKey = "non-existing-key"; // 定义不存在的对象键

    // Act Assert // 执行并断言阶段
    assertThatCode(() -> wrapper.update(objectKey, "some-object", "123456789")) // 验证更新不存在的键会抛出异常
        .isInstanceOf(PreconditionFailedException.class); // 断言抛出的是前置条件失败异常
  }

  @Test // 标记为测试方法
  public void update_WrongVersionGiven_ShouldThrowPreconditionFailedException() { // 测试使用错误版本更新对象的场景
    // Arrange // 准备阶段
    String wrongVersion = "123456789"; // 定义错误的版本号

    // Act Assert // 执行并断言阶段
    assertThatCode(() -> wrapper.update(TEST_KEY2, "another-object", wrongVersion)) // 验证使用错误版本更新会抛出异常
        .isInstanceOf(PreconditionFailedException.class); // 断言抛出的是前置条件失败异常
  }

  @Test // 标记为测试方法
  public void delete_ExistingObjectKeyGiven_ShouldDeleteObjectSuccessfully() throws Exception { // 测试删除已存在对象的场景
    // Arrange // 准备阶段
    Optional<ObjectStorageWrapperResponse> response1 = wrapper.get(TEST_KEY3); // 获取当前对象
    assertThat(response1.isPresent()).isTrue(); // 验证对象存在

    try { // 使用try-finally确保测试后恢复数据
      // Act // 执行阶段
      wrapper.delete(TEST_KEY3); // 删除对象

      // Assert // 断言阶段
      Optional<ObjectStorageWrapperResponse> response2 = wrapper.get(TEST_KEY3); // 再次获取对象
      assertThat(response2.isPresent()).isFalse(); // 验证对象已被删除
    } finally { // 无论测试成功或失败都执行
      wrapper.insert(TEST_KEY3, TEST_OBJECT3); // 重新插入对象，恢复测试数据
    }
  }

  @Test // 标记为测试方法
  public void delete_NonExistingObjectKeyGiven_ShouldThrowPreconditionFailedException() { // 测试删除不存在对象的场景
    // Arrange // 准备阶段
    String objectKey = "non-existing-key"; // 定义不存在的对象键

    // Act Assert // 执行并断言阶段
    assertThatCode(() -> wrapper.delete(objectKey)).isInstanceOf(PreconditionFailedException.class); // 验证删除不存在的键会抛出前置条件失败异常
  }

  @Test // 标记为测试方法
  public void delete_ExistingObjectKeyWithCorrectVersionGiven_ShouldDeleteObjectSuccessfully() // 测试使用正确版本删除对象的场景
      throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Optional<ObjectStorageWrapperResponse> response1 = wrapper.get(TEST_KEY1); // 获取当前对象
    assertThat(response1.isPresent()).isTrue(); // 验证对象存在
    String version = response1.get().getVersion(); // 获取当前对象的版本号

    try { // 使用try-finally确保测试后恢复数据
      // Act // 执行阶段
      wrapper.delete(TEST_KEY1, version); // 使用版本号删除对象

      // Assert // 断言阶段
      Optional<ObjectStorageWrapperResponse> response2 = wrapper.get(TEST_KEY1); // 再次获取对象
      assertThat(response2.isPresent()).isFalse(); // 验证对象已被删除
    } finally { // 无论测试成功或失败都执行
      wrapper.insert(TEST_KEY1, TEST_OBJECT1); // 重新插入对象，恢复测试数据
    }
  }

  @Test // 标记为测试方法
  public void delete_ExistingObjectKeyWithWrongVersionGiven_ShouldThrowPreconditionFailedException() // 测试使用错误版本删除对象的场景
      throws Exception { // 可能抛出异常
    // Arrange // 准备阶段
    Optional<ObjectStorageWrapperResponse> response1 = wrapper.get(TEST_KEY1); // 获取当前对象
    assertThat(response1.isPresent()).isTrue(); // 验证对象存在
    String wrongVersion = "123456789"; // 定义错误的版本号

    // Act Assert // 执行并断言阶段
    assertThatCode(() -> wrapper.delete(TEST_KEY1, wrongVersion)) // 验证使用错误版本删除会抛出异常
        .isInstanceOf(PreconditionFailedException.class); // 断言抛出的是前置条件失败异常
  }

  @Test // 标记为测试方法
  public void getKeys_WithPrefix_ShouldReturnCorrectKeys() throws Exception { // 测试使用前缀获取键的场景
    // Arrange // 准备阶段

    // Act // 执行阶段
    Set<String> keys = wrapper.getKeys(TEST_KEY_PREFIX); // 使用前缀获取所有匹配的键

    // Assert // 断言阶段
    assertThat(keys).containsExactlyInAnyOrder(TEST_KEY1, TEST_KEY2, TEST_KEY3); // 验证返回的键包含所有测试键，顺序不限
  }

  @Test // 标记为测试方法
  public void getKeys_WithNonExistingPrefix_ShouldReturnEmptySet() throws Exception { // 测试使用不存在前缀获取键的场景
    // Arrange // 准备阶段
    String nonExistingPrefix = "non-existing-prefix"; // 定义不存在的前缀

    // Act // 执行阶段
    Set<String> keys = wrapper.getKeys(nonExistingPrefix); // 使用不存在的前缀获取键

    // Assert // 断言阶段
    assertThat(keys).isEmpty(); // 验证返回的键集合为空
  }

  @Test // 标记为测试方法
  public void getKeys_WithPrefixForTheNumberOfObjectsExceedingTheListLimit_ShouldReturnAllKeys() // 测试对象数量超出列表限制时获取键的场景
      throws Exception { // 可能抛出异常
    String prefix = "prefix-"; // 定义测试前缀
    int numberOfObjects = listMaxKeys + 1; // 定义对象数量为列表限制+1
    try { // 使用try-finally确保测试后清理
      // Arrange // 准备阶段
      for (int i = 0; i < numberOfObjects; i++) { // 循环创建超出限制数量的对象
        wrapper.insert(prefix + i, "object-" + i); // 插入对象，键为prefix+i，内容为object-i
      }

      // Act // 执行阶段
      Set<String> keys = wrapper.getKeys(prefix); // 使用前缀获取所有匹配的键

      // Assert // 断言阶段
      assertThat(keys.size()).isEqualTo(numberOfObjects); // 验证返回的键数量与创建的对象数量一致
      for (int i = 0; i < numberOfObjects; i++) { // 循环验证每个键都存在
        assertThat(keys).contains(prefix + i); // 验证键集合包含prefix+i
      }
    } finally { // 无论测试成功或失败都执行
      for (int i = 0; i < numberOfObjects; i++) { // 循环删除所有创建的对象
        try { // 尝试删除对象
          wrapper.delete(prefix + i); // 删除对象
        } catch (PreconditionFailedException e) { // 捕获前置条件失败异常
          // The object may not exist if the setup failed partially, so do nothing // 如果设置部分失败，对象可能不存在，忽略异常
        }
      }
    }
  }

  @Test // 标记为测试方法
  public void deleteByPrefix_WithExistingPrefix_ShouldDeleteObjectsSuccessfully() throws Exception { // 测试使用前缀删除对象的场景
    // Arrange // 准备阶段

    try { // 使用try-finally确保测试后恢复数据
      // Act // 执行阶段
      wrapper.deleteByPrefix(TEST_KEY_PREFIX); // 使用前缀删除所有匹配的对象

      // Assert // 断言阶段
      Set<String> keys = wrapper.getKeys(TEST_KEY_PREFIX); // 使用前缀获取键
      assertThat(keys).isEmpty(); // 验证键集合为空，即所有对象已被删除
    } finally { // 无论测试成功或失败都执行
      createObjects(); // 重新创建测试对象，恢复测试数据
    }
  }

  @Test // 标记为测试方法
  public void deleteByPrefix_WithNonExistingPrefix_ShouldDoNothing() throws Exception { // 测试使用不存在前缀删除对象的场景
    // Arrange // 准备阶段
    String nonExistingPrefix = "non-existing-prefix"; // 定义不存在的前缀

    // Act // 执行阶段
    wrapper.deleteByPrefix(nonExistingPrefix); // 使用不存在的前缀删除对象

    // Assert // 断言阶段
    Set<String> keys = wrapper.getKeys(TEST_KEY_PREFIX); // 获取测试前缀的键
    assertThat(keys).containsExactlyInAnyOrder(TEST_KEY1, TEST_KEY2, TEST_KEY3); // 验证测试对象未被删除
  }

  @Test // 标记为测试方法
  public void // 测试对象数量超出列表限制时使用前缀删除的场景
      deleteByPrefix_WithPrefixForTheNumberOfObjectsExceedingTheListLimit_ShouldDeleteAllObjects()
          throws Exception { // 可能抛出异常
    String prefix = "prefix-"; // 定义测试前缀
    int numberOfObjects = listMaxKeys + 1; // 定义对象数量为列表限制+1
    try { // 使用try-finally确保测试后清理
      // Arrange // 准备阶段
      for (int i = 0; i < numberOfObjects; i++) { // 循环创建超出限制数量的对象
        wrapper.insert(prefix + i, "object-" + i); // 插入对象，键为prefix+i，内容为object-i
      }

      // Act // 执行阶段
      wrapper.deleteByPrefix(prefix); // 使用前缀删除所有匹配的对象

      // Assert // 断言阶段
      Set<String> keys = wrapper.getKeys(prefix); // 使用前缀获取键
      assertThat(keys).isEmpty(); // 验证键集合为空，即所有对象已被删除
    } finally { // 无论测试成功或失败都执行
      for (int i = 0; i < numberOfObjects; i++) { // 循环清理可能残留的对象
        try { // 尝试删除对象
          wrapper.delete(prefix + i); // 删除对象
        } catch (PreconditionFailedException e) { // 捕获前置条件失败异常
          // The object may have already been deleted, so do nothing // 对象可能已被删除，忽略异常
        }
      }
    }
  }

  @Test // 标记为测试方法
  public void close_ShouldNotThrowException() { // 测试关闭wrapper不抛出异常的场景
    // Arrange // 准备阶段
    Properties properties = getProperties(TEST_NAME); // 获取测试配置属性
    ObjectStorageConfig objectStorageConfig = // 创建对象存储配置对象
        ObjectStorageUtils.getObjectStorageConfig(new DatabaseConfig(properties)); // 从数据库配置中提取对象存储配置
    ObjectStorageWrapper wrapper = ObjectStorageWrapperFactory.create(objectStorageConfig); // 使用工厂创建对象存储包装器实例

    // Act Assert // 执行并断言阶段
    assertThatCode(wrapper::close).doesNotThrowAnyException(); // 验证关闭wrapper不会抛出任何异常
  }
}
