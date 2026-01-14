package com.scalar.db.storage.objectstorage.cloudstorage; // 包声明，定义CloudStorageWrapper测试类所在的包路径

import static org.assertj.core.api.Assertions.assertThat; // 静态导入AssertJ断言库的assertThat方法，用于测试断言
import static org.assertj.core.api.Assertions.assertThatCode; // 静态导入AssertJ的assertThatCode方法，用于测试代码块是否抛出异常
import static org.mockito.ArgumentMatchers.any; // 静态导入Mockito的any匹配器，用于匹配任意参数
import static org.mockito.ArgumentMatchers.eq; // 静态导入Mockito的eq匹配器，用于匹配特定参数值
import static org.mockito.Mockito.doAnswer; // 静态导入Mockito的doAnswer方法，用于设置mock对象的回调行为
import static org.mockito.Mockito.doReturn; // 静态导入Mockito的doReturn方法，用于设置mock对象的返回值
import static org.mockito.Mockito.mock; // 静态导入Mockito的mock方法，用于创建mock对象
import static org.mockito.Mockito.never; // 静态导入Mockito的never验证器，用于验证方法从未被调用
import static org.mockito.Mockito.verify; // 静态导入Mockito的verify方法，用于验证mock对象的调用情况
import static org.mockito.Mockito.when; // 静态导入Mockito的when方法，用于设置mock对象的行为

import com.google.api.gax.paging.Page; // 导入Google Cloud的Page接口，用于分页处理存储对象
import com.google.cloud.WriteChannel; // 导入Google Cloud的WriteChannel接口，用于写入云存储数据
import com.google.cloud.storage.Blob; // 导入Google Cloud的Blob类，表示云存储中的二进制对象
import com.google.cloud.storage.BlobId; // 导入Google Cloud的BlobId类，用于唯一标识云存储对象
import com.google.cloud.storage.BlobInfo; // 导入Google Cloud的BlobInfo类，包含云存储对象的元数据信息
import com.google.cloud.storage.Storage; // 导入Google Cloud的Storage接口，表示云存储服务
import com.google.cloud.storage.StorageBatch; // 导入Google Cloud的StorageBatch接口，用于批量操作云存储对象
import com.google.cloud.storage.StorageBatchResult; // 导入Google Cloud的StorageBatchResult类，表示批量操作的结果
import com.google.cloud.storage.StorageException; // 导入Google Cloud的StorageException类，表示云存储操作异常
import com.scalar.db.storage.objectstorage.ObjectStorageWrapperException; // 导入ScalarDB的对象存储包装器异常类
import com.scalar.db.storage.objectstorage.ObjectStorageWrapperResponse; // 导入ScalarDB的对象存储包装器响应类
import com.scalar.db.storage.objectstorage.PreconditionFailedException; // 导入ScalarDB的前置条件失败异常类
import java.nio.ByteBuffer; // 导入Java NIO的ByteBuffer类，用于字节数据缓冲区操作
import java.nio.charset.StandardCharsets; // 导入Java的StandardCharsets类，用于字符编码转换
import java.util.Arrays; // 导入Java的Arrays工具类，用于数组操作
import java.util.Collections; // 导入Java的Collections工具类，用于集合操作
import java.util.Optional; // 导入Java的Optional类，用于可能为空的容器对象
import java.util.Set; // 导入Java的Set接口，表示不重复的元素集合
import org.junit.jupiter.api.BeforeEach; // 导入JUnit 5的BeforeEach注解，用于在每个测试方法前执行初始化
import org.junit.jupiter.api.Test; // 导入JUnit 5的Test注解，用于标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于创建mock对象
import org.mockito.MockitoAnnotations; // 导入Mockito的MockitoAnnotations类，用于初始化Mock注解

public class CloudStorageWrapperTest { // CloudStorageWrapper测试类，用于测试Google Cloud Storage包装器的各种操作
  private static final String METADATA_NAMESPACE = "scalardb"; // 定义元数据命名空间常量，用于标识ScalarDB的元数据
  private static final String PROJECT_ID = "project_id"; // 定义Google Cloud项目ID常量，用于指定云存储项目
  private static final String BUCKET = "bucket"; // 定义存储桶名称常量，用于指定云存储桶
  private static final String ANY_OBJECT_KEY = "any_object_key"; // 定义任意对象键常量，用于测试对象键参数
  private static final String ANY_PREFIX = "any_prefix/"; // 定义任意前缀常量，用于测试前缀匹配操作
  private static final String ANY_DATA = "any_data"; // 定义任意数据常量，用于测试数据读写操作
  private static final long ANY_GENERATION = 12345L; // 定义任意生成号常量，用于测试对象版本控制

  @Mock private CloudStorageConfig config; // 使用Mockito创建CloudStorageConfig配置对象的mock实例
  @Mock private Storage storage; // 使用Mockito创建Google Cloud Storage服务的mock实例
  private CloudStorageWrapper wrapper; // 声明CloudStorageWrapper包装器实例，用于测试实际功能

  @BeforeEach // 在每个测试方法执行前运行此方法，用于初始化测试环境
  public void setUp() throws Exception { // 测试初始化方法，设置测试所需的各种mock对象和配置
    MockitoAnnotations.openMocks(this).close(); // 初始化所有@Mock注解的字段，创建mock对象

    when(config.getMetadataNamespace()).thenReturn(METADATA_NAMESPACE); // 配置mock对象，当调用getMetadataNamespace时返回预定义的元数据命名空间
    when(config.getProjectId()).thenReturn(PROJECT_ID); // 配置mock对象，当调用getProjectId时返回预定义的项目ID
    when(config.getBucket()).thenReturn(BUCKET); // 配置mock对象，当调用getBucket时返回预定义的存储桶名称
    when(config.getParallelUploadBlockSizeInBytes()).thenReturn(Optional.empty()); // 配置mock对象，当调用getParallelUploadBlockSizeInBytes时返回空的Optional，表示不启用并行上传
    wrapper = new CloudStorageWrapper(config, storage); // 使用配置和mock的storage对象创建CloudStorageWrapper实例
  }

  @Test // 标记为测试方法，测试获取已存在对象的功能
  public void get_ExistingObjectKeyGiven_ShouldReturnObjectData() throws Exception { // 测试方法：当给定已存在的对象键时，应该返回对象数据
    // Arrange // 测试准备阶段，设置测试数据和mock对象行为
    BlobId blobId = BlobId.of(BUCKET, ANY_OBJECT_KEY); // 创建BlobId对象，用于标识要获取的云存储对象
    Blob blob = mock(Blob.class); // 创建Blob对象的mock实例，模拟云存储对象
    when(storage.get(blobId)).thenReturn(blob); // 配置storage mock，当调用get方法时返回mock的blob对象
    when(blob.getContent()).thenReturn(ANY_DATA.getBytes(StandardCharsets.UTF_8)); // 配置blob mock，当调用getContent时返回预定义的数据字节数组
    when(blob.getGeneration()).thenReturn(ANY_GENERATION); // 配置blob mock，当调用getGeneration时返回预定义的生成号（版本号）

    // Act // 测试执行阶段，调用被测试的方法
    Optional<ObjectStorageWrapperResponse> result = wrapper.get(ANY_OBJECT_KEY); // 调用wrapper的get方法，获取指定键的对象数据

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(storage).get(blobId); // 验证storage的get方法是否被调用且使用了正确的blobId参数
    assertThat(result).isPresent(); // 断言返回的Optional对象不为空，即成功获取到对象数据
    assertThat(result.get().getPayload()).isEqualTo(ANY_DATA); // 断言返回的数据内容与预期数据一致
    assertThat(result.get().getVersion()).isEqualTo(String.valueOf(ANY_GENERATION)); // 断言返回的版本号与预期的生成号一致
  }

  @Test // 标记为测试方法，测试获取不存在对象的功能
  public void get_NonExistingObjectKeyGiven_ShouldReturnEmptyOptional() throws Exception { // 测试方法：当给定不存在的对象键时，应该返回空的Optional对象
    // Arrange // 测试准备阶段，设置mock对象行为以模拟对象不存在的情况
    BlobId blobId = BlobId.of(BUCKET, ANY_OBJECT_KEY); // 创建BlobId对象，用于标识要获取的云存储对象
    when(storage.get(blobId)).thenReturn(null); // 配置storage mock，当调用get方法时返回null，模拟对象不存在

    // Act // 测试执行阶段，调用被测试的方法
    Optional<ObjectStorageWrapperResponse> result = wrapper.get(ANY_OBJECT_KEY); // 调用wrapper的get方法，尝试获取不存在的对象

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    assertThat(result).isNotPresent(); // 断言返回的Optional对象为空，即对象不存在
  }

  @Test // 标记为测试方法，测试获取对象时发生Storage异常的情况
  public void get_StorageExceptionThrown_ShouldThrowObjectStorageWrapperException() { // 测试方法：当Storage操作抛出异常时，应该抛出ObjectStorageWrapperException
    // Arrange // 测试准备阶段，配置mock对象以抛出StorageException
    BlobId blobId = BlobId.of(BUCKET, ANY_OBJECT_KEY); // 创建BlobId对象，用于标识要获取的云存储对象
    when(storage.get(blobId)).thenThrow(new StorageException(500, "Any Error")); // 配置storage mock，当调用get方法时抛出状态码为500的StorageException

    // Act Assert // 测试执行和断言阶段，验证是否抛出预期的异常
    assertThatCode(() -> wrapper.get(ANY_OBJECT_KEY)) // 使用assertThatCode验证执行lambda表达式时是否抛出异常
        .isInstanceOf(ObjectStorageWrapperException.class); // 断言抛出的异常类型为ObjectStorageWrapperException
  }

  @Test // 标记为测试方法，测试根据前缀获取对象键列表的功能
  public void getKeys_PrefixGiven_ShouldReturnObjectKeys() throws Exception { // 测试方法：当给定前缀时，应该返回所有匹配该前缀的对象键
    // Arrange // 测试准备阶段，设置测试数据和mock对象行为
    String objectKey1 = ANY_PREFIX + "test1/object1"; // 构造第一个对象键，包含测试前缀
    String objectKey2 = ANY_PREFIX + "test1/object2"; // 构造第二个对象键，包含测试前缀
    String objectKey3 = ANY_PREFIX + "test2/object3"; // 构造第三个对象键，包含测试前缀

    Blob blob1 = mock(Blob.class); // 创建第一个Blob对象的mock实例
    Blob blob2 = mock(Blob.class); // 创建第二个Blob对象的mock实例
    Blob blob3 = mock(Blob.class); // 创建第三个Blob对象的mock实例
    when(blob1.getName()).thenReturn(objectKey1); // 配置blob1 mock，当调用getName时返回第一个对象键
    when(blob2.getName()).thenReturn(objectKey2); // 配置blob2 mock，当调用getName时返回第二个对象键
    when(blob3.getName()).thenReturn(objectKey3); // 配置blob3 mock，当调用getName时返回第三个对象键

    @SuppressWarnings("unchecked") // 抑制未检查类型转换警告，因为mock的Page<Blob>会产生类型擦除
    Page<Blob> page = mock(Page.class); // 创建Page<Blob>对象的mock实例，模拟分页结果
    when(storage.list(eq(BUCKET), any(Storage.BlobListOption.class))).thenReturn(page); // 配置storage mock，当调用list方法时返回mock的page对象
    when(page.iterateAll()).thenReturn(Arrays.asList(blob1, blob2, blob3)); // 配置page mock，当调用iterateAll时返回包含三个blob的列表

    // Act // 测试执行阶段，调用被测试的方法
    Set<String> result = wrapper.getKeys(ANY_PREFIX); // 调用wrapper的getKeys方法，获取指定前缀的所有对象键

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    assertThat(result).containsExactlyInAnyOrder(objectKey1, objectKey2, objectKey3); // 断言返回的键集合包含所有预期的对象键，顺序不限
  }

  @Test // 标记为测试方法，测试根据前缀获取对象键但无匹配对象的情况
  public void getKeys_NoObjectsWithPrefix_ShouldReturnEmptySet() throws Exception { // 测试方法：当没有对象匹配给定前缀时，应该返回空集合
    // Arrange // 测试准备阶段，配置mock对象以模拟空结果
    @SuppressWarnings("unchecked") // 抑制未检查类型转换警告
    Page<Blob> page = mock(Page.class); // 创建Page<Blob>对象的mock实例
    when(storage.list(eq(BUCKET), any(Storage.BlobListOption.class))).thenReturn(page); // 配置storage mock，当调用list方法时返回mock的page对象
    when(page.iterateAll()).thenReturn(Collections.emptyList()); // 配置page mock，当调用iterateAll时返回空列表，模拟没有匹配的对象

    // Act // 测试执行阶段，调用被测试的方法
    Set<String> result = wrapper.getKeys(ANY_PREFIX); // 调用wrapper的getKeys方法，尝试获取指定前缀的对象键

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    assertThat(result).isEmpty(); // 断言返回的键集合为空
  }

  @Test // 标记为测试方法，测试根据前缀获取对象键时发生Storage异常的情况
  public void getKeys_StorageExceptionThrown_ShouldThrowObjectStorageWrapperException() { // 测试方法：当Storage操作抛出异常时，应该抛出ObjectStorageWrapperException
    // Arrange // 测试准备阶段，配置mock对象以抛出StorageException
    when(storage.list(eq(BUCKET), any(Storage.BlobListOption.class))) // 配置storage mock，当调用list方法时
        .thenThrow(new StorageException(500, "Any Error")); // 抛出状态码为500的StorageException

    // Act Assert // 测试执行和断言阶段，验证是否抛出预期的异常
    assertThatCode(() -> wrapper.getKeys(ANY_PREFIX)) // 使用assertThatCode验证执行lambda表达式时是否抛出异常
        .isInstanceOf(ObjectStorageWrapperException.class); // 断言抛出的异常类型为ObjectStorageWrapperException
  }

  @Test // 标记为测试方法，测试插入不存在的对象的功能
  public void insert_NonExistingObjectKeyGiven_ShouldInsertObject() throws Exception { // 测试方法：当给定不存在的对象键时，应该成功插入对象
    // Arrange // 测试准备阶段，设置mock对象行为以模拟成功的写入操作
    WriteChannel writeChannel = mock(WriteChannel.class); // 创建WriteChannel对象的mock实例，模拟写入通道
    doAnswer( // 使用doAnswer设置write方法的回调行为
            invocation -> { // 定义lambda表达式来处理方法调用
              ByteBuffer buffer = invocation.getArgument(0); // 获取调用方法的第一个参数（ByteBuffer）
              int remaining = buffer.remaining(); // 获取buffer中剩余的字节数
              buffer.position(buffer.limit()); // 将buffer的位置移动到限制位置，模拟数据已写入
              return remaining; // 返回写入的字节数
            })
        .when(writeChannel) // 配置writeChannel mock的行为
        .write(any(ByteBuffer.class)); // 当调用write方法时执行上述回调
    when(storage.writer(any(BlobInfo.class), any(Storage.BlobWriteOption.class))) // 配置storage mock，当调用writer方法时
        .thenReturn(writeChannel); // 返回mock的writeChannel对象

    // Act // 测试执行阶段，调用被测试的方法
    wrapper.insert(ANY_OBJECT_KEY, ANY_DATA); // 调用wrapper的insert方法，插入指定键和数据的对象

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(storage).writer(any(BlobInfo.class), any(Storage.BlobWriteOption.class)); // 验证storage的writer方法是否被调用且使用了正确的参数
  }

  @Test // 标记为测试方法，测试插入对象时发生前置条件失败异常的情况
  public void insert_PreconditionFailed_ShouldThrowPreconditionFailedException() { // 测试方法：当插入操作因前置条件失败时，应该抛出PreconditionFailedException
    // Arrange // 测试准备阶段，配置mock对象以抛出412状态码的StorageException
    when(storage.writer(any(BlobInfo.class), any(Storage.BlobWriteOption.class))) // 配置storage mock，当调用writer方法时
        .thenThrow(new StorageException(412, "Any Error")); // 抛出状态码为412的StorageException，表示前置条件失败

    // Act Assert // 测试执行和断言阶段，验证是否抛出预期的异常
    assertThatCode(() -> wrapper.insert(ANY_OBJECT_KEY, ANY_DATA)) // 使用assertThatCode验证执行lambda表达式时是否抛出异常
        .isInstanceOf(PreconditionFailedException.class); // 断言抛出的异常类型为PreconditionFailedException
  }

  @Test // 标记为测试方法，测试插入对象时发生其他Storage异常的情况
  public void insert_OtherStorageExceptionThrown_ShouldThrowObjectStorageWrapperException() { // 测试方法：当插入操作抛出其他Storage异常时，应该抛出ObjectStorageWrapperException
    // Arrange // 测试准备阶段，配置mock对象以抛出非412状态码的StorageException
    when(storage.writer(any(BlobInfo.class), any(Storage.BlobWriteOption.class))) // 配置storage mock，当调用writer方法时
        .thenThrow(new StorageException(500, "Any Error")); // 抛出状态码为500的StorageException，表示服务器错误

    // Act Assert // 测试执行和断言阶段，验证是否抛出预期的异常
    assertThatCode(() -> wrapper.insert(ANY_OBJECT_KEY, ANY_DATA)) // 使用assertThatCode验证执行lambda表达式时是否抛出异常
        .isInstanceOf(ObjectStorageWrapperException.class); // 断言抛出的异常类型为ObjectStorageWrapperException
  }

  @Test // 标记为测试方法，测试更新已存在对象的功能
  public void update_ExistingObjectKeyGiven_ShouldUpdateObject() throws Exception { // 测试方法：当给定已存在的对象键时，应该成功更新对象
    // Arrange // 测试准备阶段，设置mock对象行为以模拟成功的更新操作
    WriteChannel writeChannel = mock(WriteChannel.class); // 创建WriteChannel对象的mock实例，模拟写入通道
    doAnswer( // 使用doAnswer设置write方法的回调行为
            invocation -> { // 定义lambda表达式来处理方法调用
              ByteBuffer buffer = invocation.getArgument(0); // 获取调用方法的第一个参数（ByteBuffer）
              int remaining = buffer.remaining(); // 获取buffer中剩余的字节数
              buffer.position(buffer.limit()); // 将buffer的位置移动到限制位置，模拟数据已写入
              return remaining; // 返回写入的字节数
            })
        .when(writeChannel) // 配置writeChannel mock的行为
        .write(any(ByteBuffer.class)); // 当调用write方法时执行上述回调
    when(storage.writer(any(BlobInfo.class), any(Storage.BlobWriteOption.class))) // 配置storage mock，当调用writer方法时
        .thenReturn(writeChannel); // 返回mock的writeChannel对象

    // Act // 测试执行阶段，调用被测试的方法
    wrapper.update(ANY_OBJECT_KEY, ANY_DATA, String.valueOf(ANY_GENERATION)); // 调用wrapper的update方法，更新指定键、数据和版本的对象

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(storage).writer(any(BlobInfo.class), any(Storage.BlobWriteOption.class)); // 验证storage的writer方法是否被调用且使用了正确的参数
  }

  @Test // 标记为测试方法，测试更新对象时发生前置条件失败异常的情况
  public void update_PreconditionFailed_ShouldThrowPreconditionFailedException() { // 测试方法：当更新操作因前置条件失败时，应该抛出PreconditionFailedException
    // Arrange // 测试准备阶段，配置mock对象以抛出412状态码的StorageException
    when(storage.writer(any(BlobInfo.class), any(Storage.BlobWriteOption.class))) // 配置storage mock，当调用writer方法时
        .thenThrow(new StorageException(412, "Any Error")); // 抛出状态码为412的StorageException，表示前置条件失败

    // Act Assert // 测试执行和断言阶段，验证是否抛出预期的异常
    assertThatCode(() -> wrapper.update(ANY_OBJECT_KEY, ANY_DATA, String.valueOf(ANY_GENERATION))) // 使用assertThatCode验证执行lambda表达式时是否抛出异常
        .isInstanceOf(PreconditionFailedException.class); // 断言抛出的异常类型为PreconditionFailedException
  }

  @Test // 标记为测试方法，测试更新对象时发生其他Storage异常的情况
  public void update_OtherStorageExceptionThrown_ShouldThrowObjectStorageWrapperException() { // 测试方法：当更新操作抛出其他Storage异常时，应该抛出ObjectStorageWrapperException
    // Arrange // 测试准备阶段，配置mock对象以抛出非412状态码的StorageException
    when(storage.writer(any(BlobInfo.class), any(Storage.BlobWriteOption.class))) // 配置storage mock，当调用writer方法时
        .thenThrow(new StorageException(500, "Any Error")); // 抛出状态码为500的StorageException，表示服务器错误

    // Act Assert // 测试执行和断言阶段，验证是否抛出预期的异常
    assertThatCode(() -> wrapper.update(ANY_OBJECT_KEY, ANY_DATA, String.valueOf(ANY_GENERATION))) // 使用assertThatCode验证执行lambda表达式时是否抛出异常
        .isInstanceOf(ObjectStorageWrapperException.class); // 断言抛出的异常类型为ObjectStorageWrapperException
  }

  @Test // 标记为测试方法，测试删除已存在对象的功能
  public void delete_ExistingObjectKeyGiven_ShouldDeleteObject() throws Exception { // 测试方法：当给定已存在的对象键时，应该成功删除对象
    // Arrange // 测试准备阶段，设置mock对象行为以模拟成功的删除操作
    BlobId blobId = BlobId.of(BUCKET, ANY_OBJECT_KEY); // 创建BlobId对象，用于标识要删除的云存储对象
    when(storage.delete(blobId)).thenReturn(true); // 配置storage mock，当调用delete方法时返回true，表示删除成功

    // Act // 测试执行阶段，调用被测试的方法
    wrapper.delete(ANY_OBJECT_KEY); // 调用wrapper的delete方法，删除指定键的对象

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(storage).delete(blobId); // 验证storage的delete方法是否被调用且使用了正确的blobId参数
  }

  @Test // 标记为测试方法，测试删除不存在对象的功能
  public void delete_NonExistingObjectKeyGiven_ShouldThrowPreconditionFailedException() { // 测试方法：当给定不存在的对象键时，应该抛出PreconditionFailedException
    // Arrange // 测试准备阶段，配置mock对象以模拟对象不存在的情况
    BlobId blobId = BlobId.of(BUCKET, ANY_OBJECT_KEY); // 创建BlobId对象，用于标识要删除的云存储对象
    when(storage.delete(blobId)).thenReturn(false); // 配置storage mock，当调用delete方法时返回false，表示对象不存在

    // Act Assert // 测试执行和断言阶段，验证是否抛出预期的异常
    assertThatCode(() -> wrapper.delete(ANY_OBJECT_KEY)) // 使用assertThatCode验证执行lambda表达式时是否抛出异常
        .isInstanceOf(PreconditionFailedException.class); // 断言抛出的异常类型为PreconditionFailedException
  }

  @Test // 标记为测试方法，测试删除对象时发生其他Storage异常的情况
  public void delete_OtherStorageExceptionThrown_ShouldThrowObjectStorageWrapperException() { // 测试方法：当删除操作抛出Storage异常时，应该抛出ObjectStorageWrapperException
    // Arrange // 测试准备阶段，配置mock对象以抛出StorageException
    BlobId blobId = BlobId.of(BUCKET, ANY_OBJECT_KEY); // 创建BlobId对象，用于标识要删除的云存储对象
    when(storage.delete(blobId)).thenThrow(new StorageException(500, "Any Error")); // 配置storage mock，当调用delete方法时抛出状态码为500的StorageException

    // Act Assert // 测试执行和断言阶段，验证是否抛出预期的异常
    assertThatCode(() -> wrapper.delete(ANY_OBJECT_KEY)) // 使用assertThatCode验证执行lambda表达式时是否抛出异常
        .isInstanceOf(ObjectStorageWrapperException.class); // 断言抛出的异常类型为ObjectStorageWrapperException
  }

  @Test // 标记为测试方法，测试带版本号删除已存在对象的功能
  public void delete_WithVersion_ExistingObjectKeyGiven_ShouldDeleteObject() throws Exception { // 测试方法：当给定已存在的对象键和版本号时，应该成功删除对象
    // Arrange // 测试准备阶段，设置mock对象行为以模拟成功的带版本删除操作
    BlobId blobId = BlobId.of(BUCKET, ANY_OBJECT_KEY); // 创建BlobId对象，用于标识要删除的云存储对象
    when(storage.delete(eq(blobId), any(Storage.BlobSourceOption.class))).thenReturn(true); // 配置storage mock，当调用delete方法时返回true，表示删除成功

    // Act // 测试执行阶段，调用被测试的方法
    wrapper.delete(ANY_OBJECT_KEY, String.valueOf(ANY_GENERATION)); // 调用wrapper的delete方法，删除指定键和版本的对象

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(storage).delete(eq(blobId), any(Storage.BlobSourceOption.class)); // 验证storage的delete方法是否被调用且使用了正确的参数
  }

  @Test // 标记为测试方法，测试带版本号删除不存在对象的功能
  public void
      delete_WithVersion_NonExistingObjectKeyGiven_ShouldThrowPreconditionFailedException() { // 测试方法：当给定不存在的对象键和版本号时，应该抛出PreconditionFailedException
    // Arrange // 测试准备阶段，配置mock对象以模拟对象不存在的情况
    BlobId blobId = BlobId.of(BUCKET, ANY_OBJECT_KEY); // 创建BlobId对象，用于标识要删除的云存储对象
    when(storage.delete(eq(blobId), any(Storage.BlobSourceOption.class))).thenReturn(false); // 配置storage mock，当调用delete方法时返回false，表示对象不存在

    // Act Assert // 测试执行和断言阶段，验证是否抛出预期的异常
    assertThatCode(() -> wrapper.delete(ANY_OBJECT_KEY, String.valueOf(ANY_GENERATION))) // 使用assertThatCode验证执行lambda表达式时是否抛出异常
        .isInstanceOf(PreconditionFailedException.class); // 断言抛出的异常类型为PreconditionFailedException
  }

  @Test // 标记为测试方法，测试带版本号删除对象时发生前置条件失败异常的情况
  public void delete_WithVersion_PreconditionFailed_ShouldThrowPreconditionFailedException() { // 测试方法：当带版本号的删除操作因前置条件失败时，应该抛出PreconditionFailedException
    // Arrange // 测试准备阶段，配置mock对象以抛出412状态码的StorageException
    BlobId blobId = BlobId.of(BUCKET, ANY_OBJECT_KEY); // 创建BlobId对象，用于标识要删除的云存储对象
    when(storage.delete(eq(blobId), any(Storage.BlobSourceOption.class))) // 配置storage mock，当调用delete方法时
        .thenThrow(new StorageException(412, "Any Error")); // 抛出状态码为412的StorageException，表示前置条件失败

    // Act Assert // 测试执行和断言阶段，验证是否抛出预期的异常
    assertThatCode(() -> wrapper.delete(ANY_OBJECT_KEY, String.valueOf(ANY_GENERATION))) // 使用assertThatCode验证执行lambda表达式时是否抛出异常
        .isInstanceOf(PreconditionFailedException.class); // 断言抛出的异常类型为PreconditionFailedException
  }

  @Test // 标记为测试方法，测试带版本号删除对象时发生其他Storage异常的情况
  public void
      delete_WithVersion_OtherStorageExceptionThrown_ShouldThrowObjectStorageWrapperException() { // 测试方法：当带版本号的删除操作抛出其他Storage异常时，应该抛出ObjectStorageWrapperException
    // Arrange // 测试准备阶段，配置mock对象以抛出非412状态码的StorageException
    BlobId blobId = BlobId.of(BUCKET, ANY_OBJECT_KEY); // 创建BlobId对象，用于标识要删除的云存储对象
    when(storage.delete(eq(blobId), any(Storage.BlobSourceOption.class))) // 配置storage mock，当调用delete方法时
        .thenThrow(new StorageException(500, "Any Error")); // 抛出状态码为500的StorageException，表示服务器错误

    // Act Assert // 测试执行和断言阶段，验证是否抛出预期的异常
    assertThatCode(() -> wrapper.delete(ANY_OBJECT_KEY, String.valueOf(ANY_GENERATION))) // 使用assertThatCode验证执行lambda表达式时是否抛出异常
        .isInstanceOf(ObjectStorageWrapperException.class); // 断言抛出的异常类型为ObjectStorageWrapperException
  }

  @Test // 标记为测试方法，测试根据前缀批量删除对象的功能
  public void deleteByPrefix_PrefixGiven_ShouldDeleteAllObjectsWithThePrefix() throws Exception { // 测试方法：当给定前缀时，应该删除所有匹配该前缀的对象
    // Arrange // 测试准备阶段，设置测试数据和mock对象行为
    String objectKey1 = ANY_PREFIX + "test1/object1"; // 构造第一个对象键，包含测试前缀
    String objectKey2 = ANY_PREFIX + "test1/object2"; // 构造第二个对象键，包含测试前缀
    String objectKey3 = ANY_PREFIX + "test2/object3"; // 构造第三个对象键，包含测试前缀

    Blob blob1 = mock(Blob.class); // 创建第一个Blob对象的mock实例
    Blob blob2 = mock(Blob.class); // 创建第二个Blob对象的mock实例
    Blob blob3 = mock(Blob.class); // 创建第三个Blob对象的mock实例
    when(blob1.getName()).thenReturn(objectKey1); // 配置blob1 mock，当调用getName时返回第一个对象键
    when(blob2.getName()).thenReturn(objectKey2); // 配置blob2 mock，当调用getName时返回第二个对象键
    when(blob3.getName()).thenReturn(objectKey3); // 配置blob3 mock，当调用getName时返回第三个对象键

    @SuppressWarnings("unchecked") // 抑制未检查类型转换警告
    Page<Blob> page = mock(Page.class); // 创建Page<Blob>对象的mock实例，模拟分页结果
    when(storage.list(eq(BUCKET), any(Storage.BlobListOption.class))).thenReturn(page); // 配置storage mock，当调用list方法时返回mock的page对象
    when(page.iterateAll()).thenReturn(Arrays.asList(blob1, blob2, blob3)); // 配置page mock，当调用iterateAll时返回包含三个blob的列表

    StorageBatch batch = mock(StorageBatch.class); // 创建StorageBatch对象的mock实例，模拟批量操作
    when(storage.batch()).thenReturn(batch); // 配置storage mock，当调用batch方法时返回mock的batch对象
    @SuppressWarnings("unchecked") // 抑制未检查类型转换警告
    StorageBatchResult<Boolean> batchResult = mock(StorageBatchResult.class); // 创建StorageBatchResult对象的mock实例，模拟批量操作结果
    doReturn(batchResult).when(batch).delete(any(BlobId.class)); // 配置batch mock，当调用delete方法时返回mock的batchResult对象

    // Act // 测试执行阶段，调用被测试的方法
    wrapper.deleteByPrefix(ANY_PREFIX); // 调用wrapper的deleteByPrefix方法，删除所有匹配指定前缀的对象

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(storage).batch(); // 验证storage的batch方法是否被调用
    verify(batch).submit(); // 验证batch的submit方法是否被调用，提交批量操作
  }

  @Test // 标记为测试方法，测试根据前缀批量删除多页对象的功能
  public void deleteByPrefix_MultiplePagesGiven_ShouldDeleteAllObjectsAcrossPages() // 测试方法：当给定多页结果时，应该删除所有页面中匹配前缀的对象
      throws Exception { // 方法可能抛出异常
    // Arrange // 测试准备阶段，设置测试数据和mock对象行为
    String objectKey1 = ANY_PREFIX + "test1/object1"; // 构造第一个对象键，包含测试前缀
    String objectKey2 = ANY_PREFIX + "test1/object2"; // 构造第二个对象键，包含测试前缀
    String objectKey3 = ANY_PREFIX + "test2/object3"; // 构造第三个对象键，包含测试前缀

    Blob blob1 = mock(Blob.class); // 创建第一个Blob对象的mock实例
    Blob blob2 = mock(Blob.class); // 创建第二个Blob对象的mock实例
    Blob blob3 = mock(Blob.class); // 创建第三个Blob对象的mock实例
    when(blob1.getName()).thenReturn(objectKey1); // 配置blob1 mock，当调用getName时返回第一个对象键
    when(blob2.getName()).thenReturn(objectKey2); // 配置blob2 mock，当调用getName时返回第二个对象键
    when(blob3.getName()).thenReturn(objectKey3); // 配置blob3 mock，当调用getName时返回第三个对象键

    // Mock with iterateAll() that returns all blobs across pages // 使用iterateAll()模拟跨页返回所有blob
    @SuppressWarnings("unchecked") // 抑制未检查类型转换警告
    Page<Blob> page = mock(Page.class); // 创建Page<Blob>对象的mock实例，模拟分页结果
    when(storage.list(eq(BUCKET), any(Storage.BlobListOption.class))).thenReturn(page); // 配置storage mock，当调用list方法时返回mock的page对象
    when(page.iterateAll()).thenReturn(Arrays.asList(blob1, blob2, blob3)); // 配置page mock，当调用iterateAll时返回包含三个blob的列表

    StorageBatch batch = mock(StorageBatch.class); // 创建StorageBatch对象的mock实例，模拟批量操作
    when(storage.batch()).thenReturn(batch); // 配置storage mock，当调用batch方法时返回mock的batch对象
    @SuppressWarnings("unchecked") // 抑制未检查类型转换警告
    StorageBatchResult<Boolean> batchResult = mock(StorageBatchResult.class); // 创建StorageBatchResult对象的mock实例，模拟批量操作结果
    doReturn(batchResult).when(batch).delete(any(BlobId.class)); // 配置batch mock，当调用delete方法时返回mock的batchResult对象

    // Act // 测试执行阶段，调用被测试的方法
    wrapper.deleteByPrefix(ANY_PREFIX); // 调用wrapper的deleteByPrefix方法，删除所有匹配指定前缀的对象

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(storage).batch(); // 验证storage的batch方法是否被调用
    verify(batch).submit(); // 验证batch的submit方法是否被调用，提交批量操作
  }

  @Test // 标记为测试方法，测试根据前缀批量删除但无匹配对象的情况
  public void deleteByPrefix_NoObjectsWithPrefix_ShouldDoNothing() throws Exception { // 测试方法：当没有对象匹配给定前缀时，应该不执行任何操作
    // Arrange // 测试准备阶段，配置mock对象以模拟空结果
    @SuppressWarnings("unchecked") // 抑制未检查类型转换警告
    Page<Blob> page = mock(Page.class); // 创建Page<Blob>对象的mock实例
    when(storage.list(eq(BUCKET), any(Storage.BlobListOption.class))).thenReturn(page); // 配置storage mock，当调用list方法时返回mock的page对象
    when(page.iterateAll()).thenReturn(Collections.emptyList()); // 配置page mock，当调用iterateAll时返回空列表，模拟没有匹配的对象

    // Act // 测试执行阶段，调用被测试的方法
    wrapper.deleteByPrefix(ANY_PREFIX); // 调用wrapper的deleteByPrefix方法，尝试删除匹配指定前缀的对象

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(storage, never()).batch(); // 验证storage的batch方法从未被调用，即没有执行批量删除操作
  }

  @Test // 标记为测试方法，测试根据前缀批量删除时发生Storage异常的情况
  public void deleteByPrefix_StorageExceptionThrown_ShouldThrowObjectStorageWrapperException() { // 测试方法：当批量删除操作抛出Storage异常时，应该抛出ObjectStorageWrapperException
    // Arrange // 测试准备阶段，配置mock对象以抛出StorageException
    when(storage.list(eq(BUCKET), any(Storage.BlobListOption.class))) // 配置storage mock，当调用list方法时
        .thenThrow(new StorageException(500, "Any Error")); // 抛出状态码为500的StorageException，表示服务器错误

    // Act Assert // 测试执行和断言阶段，验证是否抛出预期的异常
    assertThatCode(() -> wrapper.deleteByPrefix(ANY_PREFIX)) // 使用assertThatCode验证执行lambda表达式时是否抛出异常
        .isInstanceOf(ObjectStorageWrapperException.class); // 断言抛出的异常类型为ObjectStorageWrapperException
  }

  @Test // 标记为测试方法，测试关闭存储连接的功能
  public void close_ShouldCloseTheStorage() throws Exception { // 测试方法：调用close方法时，应该关闭storage连接
    // Arrange // 测试准备阶段，无需特殊设置

    // Act // 测试执行阶段，调用被测试的方法
    wrapper.close(); // 调用wrapper的close方法，关闭storage连接

    // Assert // 测试断言阶段，验证方法执行结果是否符合预期
    verify(storage).close(); // 验证storage的close方法是否被调用
  }
}