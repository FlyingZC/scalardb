package com.scalar.db.storage.objectstorage.s3; // 定义S3存储包装器测试类的包路径

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于测试断言
import static org.assertj.core.api.Assertions.assertThatCode; // 导入AssertJ的代码断言静态方法，用于验证代码执行时的异常
import static org.mockito.ArgumentMatchers.any; // 导入Mockito的任意参数匹配器，用于Mock对象的参数匹配
import static org.mockito.ArgumentMatchers.eq; // 导入Mockito的等值参数匹配器，用于验证方法调用时的具体参数
import static org.mockito.Mockito.mock; // 导入Mockito的mock方法，用于创建Mock对象
import static org.mockito.Mockito.verify; // 导入Mockito的verify方法，用于验证方法调用
import static org.mockito.Mockito.when; // 导入Mockito的when方法，用于设置Mock对象的行为

import com.scalar.db.storage.objectstorage.ConflictOccurredException; // 导入冲突发生异常类，用于处理并发冲突
import com.scalar.db.storage.objectstorage.ObjectStorageWrapperException; // 导入对象存储包装器异常类，通用的存储操作异常
import com.scalar.db.storage.objectstorage.ObjectStorageWrapperResponse; // 导入对象存储包装器响应类，封装存储操作的返回结果
import com.scalar.db.storage.objectstorage.PreconditionFailedException; // 导入前置条件失败异常类，用于处理条件检查失败的情况
import java.util.Arrays; // 导入Java数组工具类，用于数组操作
import java.util.Collections; // 导入Java集合工具类，用于创建不可修改的集合
import java.util.List; // 导入Java List接口，用于列表操作
import java.util.Optional; // 导入Java Optional类，用于可能为空的值
import java.util.Set; // 导入Java Set接口，用于集合操作
import java.util.concurrent.CompletableFuture; // 导入Java异步编程类，用于异步操作
import java.util.function.Consumer; // 导入Java函数式接口，用于消费者操作
import org.junit.jupiter.api.BeforeEach; // 导入JUnit 5的BeforeEach注解，用于在每个测试方法前执行初始化
import org.junit.jupiter.api.Test; // 导入JUnit 5的Test注解，用于标记测试方法
import org.mockito.ArgumentCaptor; // 导入Mockito的参数捕获器，用于捕获方法调用时的参数
import org.mockito.Mock; // 导入Mockito的Mock注解，用于自动创建Mock对象
import org.mockito.MockitoAnnotations; // 导入Mockito注解初始化类，用于初始化Mock注解
import software.amazon.awssdk.core.ResponseBytes; // 导入AWS SDK响应字节类，用于处理响应数据
import software.amazon.awssdk.core.async.AsyncRequestBody; // 导入AWS SDK异步请求体类，用于异步请求
import software.amazon.awssdk.core.async.AsyncResponseTransformer; // 导入AWS SDK异步响应转换器，用于异步响应处理
import software.amazon.awssdk.services.s3.S3AsyncClient; // 导入AWS S3异步客户端接口，用于异步S3操作
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest; // 导入S3删除对象请求类，用于删除单个对象
import software.amazon.awssdk.services.s3.model.DeleteObjectResponse; // 导入S3删除对象响应类，封装删除操作的返回结果
import software.amazon.awssdk.services.s3.model.DeleteObjectsRequest; // 导入S3批量删除对象请求类，用于批量删除对象
import software.amazon.awssdk.services.s3.model.DeleteObjectsResponse; // 导入S3批量删除对象响应类，封装批量删除的返回结果
import software.amazon.awssdk.services.s3.model.GetObjectRequest; // 导入S3获取对象请求类，用于获取对象
import software.amazon.awssdk.services.s3.model.GetObjectResponse; // 导入S3获取对象响应类，封装获取操作的返回结果
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request; // 导入S3列出对象V2请求类，用于列出对象
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response; // 导入S3列出对象V2响应类，封装列出操作的返回结果
import software.amazon.awssdk.services.s3.model.ObjectIdentifier; // 导入S3对象标识符类，用于标识要操作的对象
import software.amazon.awssdk.services.s3.model.PutObjectRequest; // 导入S3上传对象请求类，用于上传对象
import software.amazon.awssdk.services.s3.model.PutObjectResponse; // 导入S3上传对象响应类，封装上传操作的返回结果
import software.amazon.awssdk.services.s3.model.S3Exception; // 导入S3异常类，用于处理S3操作异常
import software.amazon.awssdk.services.s3.model.S3Object; // 导入S3对象类，表示S3中的一个对象
import software.amazon.awssdk.services.s3.paginators.ListObjectsV2Publisher; // 导入S3列出对象V2分页发布器，用于处理分页结果

public class S3WrapperTest { // S3包装器测试类，用于测试S3Wrapper类的各种操作
  private static final String METADATA_NAMESPACE = "scalardb"; // 定义元数据命名空间常量，用于标识ScalarDB的元数据
  private static final String REGION = "us-west-2"; // 定义AWS区域常量，指定S3存储桶所在的区域
  private static final String BUCKET = "bucket"; // 定义S3存储桶名称常量，用于测试的存储桶名
  private static final String ANY_OBJECT_KEY = "any_object_key"; // 定义任意对象键常量，用于测试的对象键
  private static final String ANY_PREFIX = "any_prefix/"; // 定义任意前缀常量，用于测试的对象键前缀
  private static final String ANY_DATA = "any_data"; // 定义任意数据常量，用于测试的对象数据内容
  private static final String ANY_ETAG = "any_etag"; // 定义任意ETag常量，用于测试的对象版本标识

  @Mock private S3Config config; // 使用Mock注解创建S3配置对象的Mock，用于模拟配置
  @Mock private S3AsyncClient client; // 使用Mock注解创建S3异步客户端的Mock，用于模拟S3操作
  private S3Wrapper wrapper; // 声明S3包装器实例，用于测试的S3Wrapper对象

  @BeforeEach // JUnit 5注解，表示在每个测试方法执行前运行此方法
  public void setUp() throws Exception { // 测试前置设置方法，用于初始化测试环境
    MockitoAnnotations.openMocks(this).close(); // 初始化Mock注解，自动创建@Mock注解的字段

    when(config.getMetadataNamespace()).thenReturn(METADATA_NAMESPACE); // 设置Mock配置的元数据命名空间返回值
    when(config.getRegion()).thenReturn(REGION); // 设置Mock配置的区域返回值
    when(config.getBucket()).thenReturn(BUCKET); // 设置Mock配置的存储桶返回值
    wrapper = new S3Wrapper(config, client); // 使用Mock配置和客户端创建S3Wrapper实例
  }

  @Test // JUnit 5注解，标记此方法为测试方法
  @SuppressWarnings("unchecked") // 抑制未检查类型转换的警告，因为Mockito的泛型匹配
  public void get_ExistingObjectKeyGiven_ShouldCallClientGetObjectAsBytes() throws Exception { // 测试方法：验证当给定存在的对象键时，应该调用客户端的getObjectAsBytes方法
    // Arrange // 测试准备阶段，设置测试数据和Mock行为
    GetObjectRequest request = // 创建获取对象请求，指定存储桶和对象键
        GetObjectRequest.builder().bucket(BUCKET).key(ANY_OBJECT_KEY).build(); // 使用构建器模式创建请求对象

    ResponseBytes<GetObjectResponse> responseBytes = mock(ResponseBytes.class); // 创建响应字节的Mock对象
    GetObjectResponse getObjectResponse = mock(GetObjectResponse.class); // 创建获取对象响应的Mock对象

    when(client.getObject(any(GetObjectRequest.class), any(AsyncResponseTransformer.class))) // 设置Mock客户端的getObject方法行为
        .thenReturn(CompletableFuture.completedFuture(responseBytes)); // 返回已完成的Future，包含响应字节
    when(responseBytes.asUtf8String()).thenReturn(ANY_DATA); // 设置响应字节的UTF-8字符串返回值
    when(responseBytes.response()).thenReturn(getObjectResponse); // 设置响应字节的响应对象返回值
    when(getObjectResponse.eTag()).thenReturn(ANY_ETAG); // 设置响应对象的ETag返回值

    // Act // 测试执行阶段，调用被测试的方法
    Optional<ObjectStorageWrapperResponse> result = wrapper.get(ANY_OBJECT_KEY); // 调用S3Wrapper的get方法获取对象

    // Assert // 测试断言阶段，验证结果是否符合预期
    verify(client).getObject(eq(request), any(AsyncResponseTransformer.class)); // 验证客户端的getObject方法被调用，参数匹配请求
    assertThat(result).isPresent(); // 断言结果存在，即Optional不为空
    assertThat(result.get().getPayload()).isEqualTo(ANY_DATA); // 断言结果的负载数据等于预期的数据
    assertThat(result.get().getVersion()).isEqualTo(ANY_ETAG); // 断言结果的版本等于预期的ETag
  }

  @Test // JUnit 5注解，标记此方法为测试方法
  @SuppressWarnings("unchecked") // 抑制未检查类型转换的警告
  public void get_NonExistingObjectKeyGiven_ShouldReturnEmptyOptional() throws Exception { // 测试方法：验证当给定不存在的对象键时，应该返回空的Optional
    // Arrange // 测试准备阶段
    CompletableFuture<ResponseBytes<GetObjectResponse>> failedFuture = new CompletableFuture<>(); // 创建失败的Future对象
    failedFuture.completeExceptionally(S3Exception.builder().statusCode(404).build()); // 设置Future以404异常完成，模拟对象不存在
    when(client.getObject(any(GetObjectRequest.class), any(AsyncResponseTransformer.class))) // 设置Mock客户端的getObject方法行为
        .thenReturn(failedFuture); // 返回失败的Future

    // Act // 测试执行阶段
    Optional<ObjectStorageWrapperResponse> result = wrapper.get(ANY_OBJECT_KEY); // 调用S3Wrapper的get方法获取不存在的对象

    // Assert // 测试断言阶段
    assertThat(result).isNotPresent(); // 断言结果不存在，即Optional为空
  }

  @Test // JUnit 5注解，标记此方法为测试方法
  @SuppressWarnings("unchecked") // 抑制未检查类型转换的警告
  public void get_OtherS3ExceptionThrown_ShouldThrowObjectStorageWrapperException() { // 测试方法：验证当抛出其他S3异常时，应该抛出ObjectStorageWrapperException
    // Arrange // 测试准备阶段
    CompletableFuture<ResponseBytes<GetObjectResponse>> failedFuture = new CompletableFuture<>(); // 创建失败的Future对象
    failedFuture.completeExceptionally(S3Exception.builder().statusCode(500).build()); // 设置Future以500异常完成，模拟服务器错误
    when(client.getObject(any(GetObjectRequest.class), any(AsyncResponseTransformer.class))) // 设置Mock客户端的getObject方法行为
        .thenReturn(failedFuture); // 返回失败的Future

    // Act & Assert // 测试执行和断言阶段
    assertThatCode(() -> wrapper.get(ANY_OBJECT_KEY)) // 使用AssertJ验证代码执行时抛出异常
        .isInstanceOf(ObjectStorageWrapperException.class); // 断言抛出的异常是ObjectStorageWrapperException类型
  }

  @Test // JUnit 5注解，标记此方法为测试方法
  public void getKeys_PrefixGiven_ShouldCallClientListObjectsV2Paginator() throws Exception { // 测试方法：验证当给定前缀时，应该调用客户端的listObjectsV2Paginator方法
    // Arrange // 测试准备阶段
    String objectKey1 = ANY_PREFIX + "test1/object1"; // 定义第一个对象键，使用前缀
    String objectKey2 = ANY_PREFIX + "test1/object2"; // 定义第二个对象键，使用前缀
    String objectKey3 = ANY_PREFIX + "test2/object3"; // 定义第三个对象键，使用前缀
    ListObjectsV2Request request = // 创建列出对象V2请求，指定存储桶和前缀
        ListObjectsV2Request.builder().bucket(BUCKET).prefix(ANY_PREFIX).build(); // 使用构建器模式创建请求对象

    S3Object s3Object1 = mock(S3Object.class); // 创建第一个S3对象的Mock
    S3Object s3Object2 = mock(S3Object.class); // 创建第二个S3对象的Mock
    S3Object s3Object3 = mock(S3Object.class); // 创建第三个S3对象的Mock
    when(s3Object1.key()).thenReturn(objectKey1); // 设置第一个对象的键返回值
    when(s3Object2.key()).thenReturn(objectKey2); // 设置第二个对象的键返回值
    when(s3Object3.key()).thenReturn(objectKey3); // 设置第三个对象的键返回值

    // Mock paginated responses with 2 pages // 模拟分页响应，共2页
    ListObjectsV2Response response1 = mock(ListObjectsV2Response.class); // 创建第一页响应的Mock
    ListObjectsV2Response response2 = mock(ListObjectsV2Response.class); // 创建第二页响应的Mock
    when(response1.contents()).thenReturn(Arrays.asList(s3Object1, s3Object2)); // 设置第一页包含前两个对象
    when(response2.contents()).thenReturn(Collections.singletonList(s3Object3)); // 设置第二页包含第三个对象

    // Mock the paginator // 模拟分页器
    ListObjectsV2Publisher paginator = mock(ListObjectsV2Publisher.class); // 创建分页发布器的Mock
    when(client.listObjectsV2Paginator(any(ListObjectsV2Request.class))).thenReturn(paginator); // 设置客户端返回分页发布器
    @SuppressWarnings("unchecked") // 抑制未检查类型转换的警告
    Consumer<ListObjectsV2Response> consumer = any(Consumer.class); // 创建任意消费者的匹配器
    when(paginator.subscribe(consumer)) // 设置分页发布器的订阅行为
        .thenAnswer( // 使用thenAnswer自定义订阅逻辑
            invocation -> { // lambda表达式，处理订阅调用
              Consumer<ListObjectsV2Response> actualConsumer = invocation.getArgument(0); // 获取实际的消费者
              actualConsumer.accept(response1); // 消费者接受第一页响应
              actualConsumer.accept(response2); // 消费者接受第二页响应
              return CompletableFuture.completedFuture(null); // 返回已完成的Future
            });

    // Act // 测试执行阶段
    Set<String> result = wrapper.getKeys(ANY_PREFIX); // 调用S3Wrapper的getKeys方法获取指定前缀的所有键

    // Assert // 测试断言阶段
    verify(client).listObjectsV2Paginator(eq(request)); // 验证客户端的listObjectsV2Paginator方法被调用
    assertThat(result).containsExactlyInAnyOrder(objectKey1, objectKey2, objectKey3); // 断言结果包含所有三个对象键，顺序不限
  }

  @Test // JUnit 5注解，标记此方法为测试方法
  public void getKeys_NoObjectsWithPrefix_ShouldReturnEmptySet() throws Exception { // 测试方法：验证当没有对象匹配前缀时，应该返回空集合
    // Arrange // 测试准备阶段
    // Mock paginated response with no objects // 模拟没有对象的分页响应
    ListObjectsV2Response response = mock(ListObjectsV2Response.class); // 创建响应的Mock
    when(response.contents()).thenReturn(Collections.emptyList()); // 设置响应内容为空列表

    // Mock the paginator // 模拟分页器
    ListObjectsV2Publisher paginator = mock(ListObjectsV2Publisher.class); // 创建分页发布器的Mock
    when(client.listObjectsV2Paginator(any(ListObjectsV2Request.class))).thenReturn(paginator); // 设置客户端返回分页发布器

    @SuppressWarnings("unchecked") // 抑制未检查类型转换的警告
    Consumer<ListObjectsV2Response> consumer = any(Consumer.class); // 创建任意消费者的匹配器
    when(paginator.subscribe(consumer)) // 设置分页发布器的订阅行为
        .thenAnswer( // 使用thenAnswer自定义订阅逻辑
            invocation -> { // lambda表达式，处理订阅调用
              Consumer<ListObjectsV2Response> actualConsumer = invocation.getArgument(0); // 获取实际的消费者
              actualConsumer.accept(response); // 消费者接受响应
              return CompletableFuture.completedFuture(null); // 返回已完成的Future
            });

    // Act // 测试执行阶段
    Set<String> result = wrapper.getKeys(ANY_PREFIX); // 调用S3Wrapper的getKeys方法获取指定前缀的所有键

    // Assert // 测试断言阶段
    assertThat(result).isEmpty(); // 断言结果为空集合
  }

  @Test // JUnit 5注解，标记此方法为测试方法
  public void getKeys_S3ExceptionThrown_ShouldThrowObjectStorageWrapperException() { // 测试方法：验证当抛出S3异常时，应该抛出ObjectStorageWrapperException
    // Arrange // 测试准备阶段
    String prefix = "test-prefix/"; // 定义测试前缀

    ListObjectsV2Publisher paginator = mock(ListObjectsV2Publisher.class); // 创建分页发布器的Mock
    when(client.listObjectsV2Paginator(any(ListObjectsV2Request.class))).thenReturn(paginator); // 设置客户端返回分页发布器

    CompletableFuture<Void> failedFuture = new CompletableFuture<>(); // 创建失败的Future对象
    failedFuture.completeExceptionally(S3Exception.builder().statusCode(500).build()); // 设置Future以500异常完成
    @SuppressWarnings("unchecked") // 抑制未检查类型转换的警告
    Consumer<ListObjectsV2Response> consumer = any(Consumer.class); // 创建任意消费者的匹配器
    when(paginator.subscribe(consumer)).thenReturn(failedFuture); // 设置分页发布器返回失败的Future

    // Act & Assert // 测试执行和断言阶段
    assertThatCode(() -> wrapper.getKeys(prefix)).isInstanceOf(ObjectStorageWrapperException.class); // 验证代码执行时抛出ObjectStorageWrapperException
  }

  @Test // JUnit 5注解，标记此方法为测试方法
  public void insert_NonExistingObjectKeyGiven_ShouldCallClientPutObject() throws Exception { // 测试方法：验证当给定不存在的对象键时，应该调用客户端的putObject方法
    // Arrange // 测试准备阶段
    PutObjectRequest request = // 创建上传对象请求，指定存储桶、对象键和条件
        PutObjectRequest.builder().bucket(BUCKET).key(ANY_OBJECT_KEY).ifNoneMatch("*").build(); // 使用ifNoneMatch条件确保对象不存在

    PutObjectResponse putObjectResponse = mock(PutObjectResponse.class); // 创建上传对象响应的Mock
    when(client.putObject(any(PutObjectRequest.class), any(AsyncRequestBody.class))) // 设置Mock客户端的putObject方法行为
        .thenReturn(CompletableFuture.completedFuture(putObjectResponse)); // 返回已完成的Future

    // Act // 测试执行阶段
    wrapper.insert(ANY_OBJECT_KEY, ANY_DATA); // 调用S3Wrapper的insert方法插入对象

    // Assert // 测试断言阶段
    ArgumentCaptor<AsyncRequestBody> requestBodyCaptor = // 创建请求体参数捕获器
        ArgumentCaptor.forClass(AsyncRequestBody.class); // 用于捕获AsyncRequestBody类型的参数
    verify(client).putObject(eq(request), requestBodyCaptor.capture()); // 验证客户端的putObject方法被调用，并捕获请求体
    assertThat(requestBodyCaptor.getValue()).isNotNull(); // 断言捕获的请求体不为空
  }

  @Test // JUnit 5注解，标记此方法为测试方法
  public void insert_S3ExceptionWith412Thrown_ShouldThrowPreconditionFailedException() { // 测试方法：验证当抛出412异常时，应该抛出PreconditionFailedException
    // Arrange // 测试准备阶段
    CompletableFuture<PutObjectResponse> failedFuture = new CompletableFuture<>(); // 创建失败的Future对象
    failedFuture.completeExceptionally(S3Exception.builder().statusCode(412).build()); // 设置Future以412异常完成，表示前置条件失败
    when(client.putObject(any(PutObjectRequest.class), any(AsyncRequestBody.class))) // 设置Mock客户端的putObject方法行为
        .thenReturn(failedFuture); // 返回失败的Future

    // Act & Assert // 测试执行和断言阶段
    assertThatCode(() -> wrapper.insert(ANY_OBJECT_KEY, ANY_DATA)) // 验证代码执行时抛出异常
        .isInstanceOf(PreconditionFailedException.class); // 断言抛出的异常是PreconditionFailedException类型
  }

  @Test // JUnit 5注解，标记此方法为测试方法
  public void insert_S3ExceptionWith409Thrown_ShouldThrowConflictOccurredException() { // 测试方法：验证当抛出409异常时，应该抛出ConflictOccurredException
    // Arrange // 测试准备阶段
    CompletableFuture<PutObjectResponse> failedFuture = new CompletableFuture<>(); // 创建失败的Future对象
    failedFuture.completeExceptionally(S3Exception.builder().statusCode(409).build()); // 设置Future以409异常完成，表示冲突发生
    when(client.putObject(any(PutObjectRequest.class), any(AsyncRequestBody.class))) // 设置Mock客户端的putObject方法行为
        .thenReturn(failedFuture); // 返回失败的Future

    // Act & Assert // 测试执行和断言阶段
    assertThatCode(() -> wrapper.insert(ANY_OBJECT_KEY, ANY_DATA)) // 验证代码执行时抛出异常
        .isInstanceOf(com.scalar.db.storage.objectstorage.ConflictOccurredException.class); // 断言抛出的异常是ConflictOccurredException类型
  }

  @Test // JUnit 5注解，标记此方法为测试方法
  public void insert_OtherS3ExceptionThrown_ShouldThrowObjectStorageWrapperException() { // 测试方法：验证当抛出其他S3异常时，应该抛出ObjectStorageWrapperException
    // Arrange // 测试准备阶段
    CompletableFuture<PutObjectResponse> failedFuture = new CompletableFuture<>(); // 创建失败的Future对象
    failedFuture.completeExceptionally(S3Exception.builder().statusCode(500).build()); // 设置Future以500异常完成，表示服务器错误
    when(client.putObject(any(PutObjectRequest.class), any(AsyncRequestBody.class))) // 设置Mock客户端的putObject方法行为
        .thenReturn(failedFuture); // 返回失败的Future

    // Act & Assert // 测试执行和断言阶段
    assertThatCode(() -> wrapper.insert(ANY_OBJECT_KEY, ANY_DATA)) // 验证代码执行时抛出异常
        .isInstanceOf(ObjectStorageWrapperException.class); // 断言抛出的异常是ObjectStorageWrapperException类型
  }

  @Test // JUnit 5注解，标记此方法为测试方法
  public void update_ExistingObjectKeyGiven_ShouldCallClientPutObjectWithETag() throws Exception { // 测试方法：验证当给定存在的对象键时，应该调用客户端的putObject方法并附带ETag
    // Arrange // 测试准备阶段
    PutObjectRequest request = // 创建上传对象请求，指定存储桶、对象键和ETag条件
        PutObjectRequest.builder().bucket(BUCKET).key(ANY_OBJECT_KEY).ifMatch(ANY_ETAG).build(); // 使用ifMatch条件确保对象ETag匹配

    PutObjectResponse putObjectResponse = mock(PutObjectResponse.class); // 创建上传对象响应的Mock
    when(client.putObject(any(PutObjectRequest.class), any(AsyncRequestBody.class))) // 设置Mock客户端的putObject方法行为
        .thenReturn(CompletableFuture.completedFuture(putObjectResponse)); // 返回已完成的Future

    // Act // 测试执行阶段
    wrapper.update(ANY_OBJECT_KEY, ANY_DATA, ANY_ETAG); // 调用S3Wrapper的update方法更新对象

    // Assert // 测试断言阶段
    ArgumentCaptor<AsyncRequestBody> requestBodyCaptor = // 创建请求体参数捕获器
        ArgumentCaptor.forClass(AsyncRequestBody.class); // 用于捕获AsyncRequestBody类型的参数
    verify(client).putObject(eq(request), requestBodyCaptor.capture()); // 验证客户端的putObject方法被调用，并捕获请求体
    assertThat(requestBodyCaptor.getValue()).isNotNull(); // 断言捕获的请求体不为空
  }

  @Test // JUnit 5注解，标记此方法为测试方法
  public void update_S3ExceptionWith412Thrown_ShouldThrowPreconditionFailedException() { // 测试方法：验证当抛出412异常时，应该抛出PreconditionFailedException
    // Arrange // 测试准备阶段
    CompletableFuture<PutObjectResponse> failedFuture = new CompletableFuture<>(); // 创建失败的Future对象
    failedFuture.completeExceptionally(S3Exception.builder().statusCode(412).build()); // 设置Future以412异常完成，表示前置条件失败
    when(client.putObject(any(PutObjectRequest.class), any(AsyncRequestBody.class))) // 设置Mock客户端的putObject方法行为
        .thenReturn(failedFuture); // 返回失败的Future

    // Act & Assert // 测试执行和断言阶段
    assertThatCode(() -> wrapper.update(ANY_OBJECT_KEY, ANY_DATA, ANY_ETAG)) // 验证代码执行时抛出异常
        .isInstanceOf(PreconditionFailedException.class); // 断言抛出的异常是PreconditionFailedException类型
  }

  @Test // JUnit 5注解，标记此方法为测试方法
  public void update_S3ExceptionWith409Thrown_ShouldThrowConflictOccurredException() { // 测试方法：验证当抛出409异常时，应该抛出ConflictOccurredException
    // Arrange // 测试准备阶段
    CompletableFuture<PutObjectResponse> failedFuture = new CompletableFuture<>(); // 创建失败的Future对象
    failedFuture.completeExceptionally(S3Exception.builder().statusCode(409).build()); // 设置Future以409异常完成，表示冲突发生
    when(client.putObject(any(PutObjectRequest.class), any(AsyncRequestBody.class))) // 设置Mock客户端的putObject方法行为
        .thenReturn(failedFuture); // 返回失败的Future

    // Act & Assert // 测试执行和断言阶段
    assertThatCode(() -> wrapper.update(ANY_OBJECT_KEY, ANY_DATA, ANY_ETAG)) // 验证代码执行时抛出异常
        .isInstanceOf(ConflictOccurredException.class); // 断言抛出的异常是ConflictOccurredException类型
  }

  @Test // JUnit 5注解，标记此方法为测试方法
  public void update_OtherS3ExceptionThrown_ShouldThrowObjectStorageWrapperException() { // 测试方法：验证当抛出其他S3异常时，应该抛出ObjectStorageWrapperException
    // Arrange // 测试准备阶段
    CompletableFuture<PutObjectResponse> failedFuture = new CompletableFuture<>(); // 创建失败的Future对象
    failedFuture.completeExceptionally(S3Exception.builder().statusCode(500).build()); // 设置Future以500异常完成，表示服务器错误
    when(client.putObject(any(PutObjectRequest.class), any(AsyncRequestBody.class))) // 设置Mock客户端的putObject方法行为
        .thenReturn(failedFuture); // 返回失败的Future

    // Act & Assert // 测试执行和断言阶段
    assertThatCode(() -> wrapper.update(ANY_OBJECT_KEY, ANY_DATA, ANY_ETAG)) // 验证代码执行时抛出异常
        .isInstanceOf(ObjectStorageWrapperException.class); // 断言抛出的异常是ObjectStorageWrapperException类型
  }

  @Test // JUnit 5注解，标记此方法为测试方法
  public void delete_ExistingObjectKeyGiven_ShouldCallClientDeleteObject() throws Exception { // 测试方法：验证当给定存在的对象键时，应该调用客户端的deleteObject方法
    // Arrange // 测试准备阶段
    DeleteObjectRequest request = // 创建删除对象请求，指定存储桶、对象键和条件
        DeleteObjectRequest.builder().bucket(BUCKET).key(ANY_OBJECT_KEY).ifMatch("*").build(); // 使用ifMatch条件确保对象存在

    DeleteObjectResponse deleteObjectResponse = mock(DeleteObjectResponse.class); // 创建删除对象响应的Mock
    when(client.deleteObject(any(DeleteObjectRequest.class))) // 设置Mock客户端的deleteObject方法行为
        .thenReturn(CompletableFuture.completedFuture(deleteObjectResponse)); // 返回已完成的Future

    // Act // 测试执行阶段
    wrapper.delete(ANY_OBJECT_KEY); // 调用S3Wrapper的delete方法删除对象

    // Assert // 测试断言阶段
    verify(client).deleteObject(eq(request)); // 验证客户端的deleteObject方法被调用，参数匹配请求
  }

  @Test // JUnit 5注解，标记此方法为测试方法
  public void delete_NonExistingObjectKeyGiven_ShouldThrowPreconditionFailedException() { // 测试方法：验证当给定不存在的对象键时，应该抛出PreconditionFailedException
    // Arrange // 测试准备阶段
    CompletableFuture<DeleteObjectResponse> failedFuture = new CompletableFuture<>(); // 创建失败的Future对象
    failedFuture.completeExceptionally(S3Exception.builder().statusCode(404).build()); // 设置Future以404异常完成，表示对象不存在
    when(client.deleteObject(any(DeleteObjectRequest.class))).thenReturn(failedFuture); // 设置Mock客户端的deleteObject方法返回失败的Future

    // Act & Assert // 测试执行和断言阶段
    assertThatCode(() -> wrapper.delete(ANY_OBJECT_KEY)) // 验证代码执行时抛出异常
        .isInstanceOf(PreconditionFailedException.class); // 断言抛出的异常是PreconditionFailedException类型
  }

  @Test // JUnit 5注解，标记此方法为测试方法
  public void delete_OtherS3ExceptionThrown_ShouldThrowObjectStorageWrapperException() { // 测试方法：验证当抛出其他S3异常时，应该抛出ObjectStorageWrapperException
    // Arrange // 测试准备阶段
    CompletableFuture<DeleteObjectResponse> failedFuture = new CompletableFuture<>(); // 创建失败的Future对象
    failedFuture.completeExceptionally(S3Exception.builder().statusCode(500).build()); // 设置Future以500异常完成，表示服务器错误
    when(client.deleteObject(any(DeleteObjectRequest.class))).thenReturn(failedFuture); // 设置Mock客户端的deleteObject方法返回失败的Future

    // Act & Assert // 测试执行和断言阶段
    assertThatCode(() -> wrapper.delete(ANY_OBJECT_KEY)) // 验证代码执行时抛出异常
        .isInstanceOf(ObjectStorageWrapperException.class); // 断言抛出的异常是ObjectStorageWrapperException类型
  }

  @Test // JUnit 5注解，标记此方法为测试方法
  public void delete_WithVersion_ExistingObjectKeyGiven_ShouldCallClientDeleteObjectWithETag() // 测试方法：验证当给定存在的对象键和版本时，应该调用客户端的deleteObject方法并附带ETag
      throws Exception { // 可能抛出异常
    // Arrange // 测试准备阶段
    DeleteObjectRequest request = // 创建删除对象请求，指定存储桶、对象键和ETag条件
        DeleteObjectRequest.builder().bucket(BUCKET).key(ANY_OBJECT_KEY).ifMatch(ANY_ETAG).build(); // 使用ifMatch条件确保对象ETag匹配

    DeleteObjectResponse deleteObjectResponse = mock(DeleteObjectResponse.class); // 创建删除对象响应的Mock
    when(client.deleteObject(any(DeleteObjectRequest.class))) // 设置Mock客户端的deleteObject方法行为
        .thenReturn(CompletableFuture.completedFuture(deleteObjectResponse)); // 返回已完成的Future

    // Act // 测试执行阶段
    wrapper.delete(ANY_OBJECT_KEY, ANY_ETAG); // 调用S3Wrapper的delete方法删除指定版本的对象

    // Assert // 测试断言阶段
    verify(client).deleteObject(eq(request)); // 验证客户端的deleteObject方法被调用，参数匹配请求
  }

  @Test // JUnit 5注解，标记此方法为测试方法
  public void // 方法名跨行
      delete_WithVersion_NonExistingObjectKeyGiven_ShouldThrowPreconditionFailedException() { // 测试方法：验证当给定不存在的对象键时，应该抛出PreconditionFailedException
    // Arrange // 测试准备阶段
    CompletableFuture<DeleteObjectResponse> failedFuture = new CompletableFuture<>(); // 创建失败的Future对象
    failedFuture.completeExceptionally(S3Exception.builder().statusCode(404).build()); // 设置Future以404异常完成，表示对象不存在
    when(client.deleteObject(any(DeleteObjectRequest.class))).thenReturn(failedFuture); // 设置Mock客户端的deleteObject方法返回失败的Future

    // Act & Assert // 测试执行和断言阶段
    assertThatCode(() -> wrapper.delete(ANY_OBJECT_KEY, ANY_ETAG)) // 验证代码执行时抛出异常
        .isInstanceOf(PreconditionFailedException.class); // 断言抛出的异常是PreconditionFailedException类型
  }

  @Test // JUnit 5注解，标记此方法为测试方法
  public void delete_WithVersion_S3ExceptionWith412Thrown_ShouldThrowPreconditionFailedException() { // 测试方法：验证当抛出412异常时，应该抛出PreconditionFailedException
    // Arrange // 测试准备阶段
    CompletableFuture<DeleteObjectResponse> failedFuture = new CompletableFuture<>(); // 创建失败的Future对象
    failedFuture.completeExceptionally(S3Exception.builder().statusCode(412).build()); // 设置Future以412异常完成，表示前置条件失败
    when(client.deleteObject(any(DeleteObjectRequest.class))).thenReturn(failedFuture); // 设置Mock客户端的deleteObject方法返回失败的Future

    // Act & Assert // 测试执行和断言阶段
    assertThatCode(() -> wrapper.delete(ANY_OBJECT_KEY, ANY_ETAG)) // 验证代码执行时抛出异常
        .isInstanceOf(PreconditionFailedException.class); // 断言抛出的异常是PreconditionFailedException类型
  }

  @Test // JUnit 5注解，标记此方法为测试方法
  public void delete_WithVersion_S3ExceptionWith409Thrown_ShouldThrowConflictOccurredException() { // 测试方法：验证当抛出409异常时，应该抛出ConflictOccurredException
    // Arrange // 测试准备阶段
    CompletableFuture<DeleteObjectResponse> failedFuture = new CompletableFuture<>(); // 创建失败的Future对象
    failedFuture.completeExceptionally(S3Exception.builder().statusCode(409).build()); // 设置Future以409异常完成，表示冲突发生
    when(client.deleteObject(any(DeleteObjectRequest.class))).thenReturn(failedFuture); // 设置Mock客户端的deleteObject方法返回失败的Future

    // Act & Assert // 测试执行和断言阶段
    assertThatCode(() -> wrapper.delete(ANY_OBJECT_KEY, ANY_ETAG)) // 验证代码执行时抛出异常
        .isInstanceOf(ConflictOccurredException.class); // 断言抛出的异常是ConflictOccurredException类型
  }

  @Test // JUnit 5注解，标记此方法为测试方法
  public void delete_WithVersion_OtherS3ExceptionThrown_ShouldThrowObjectStorageWrapperException() { // 测试方法：验证当抛出其他S3异常时，应该抛出ObjectStorageWrapperException
    // Arrange // 测试准备阶段
    CompletableFuture<DeleteObjectResponse> failedFuture = new CompletableFuture<>(); // 创建失败的Future对象
    failedFuture.completeExceptionally(S3Exception.builder().statusCode(500).build()); // 设置Future以500异常完成，表示服务器错误
    when(client.deleteObject(any(DeleteObjectRequest.class))).thenReturn(failedFuture); // 设置Mock客户端的deleteObject方法返回失败的Future

    // Act & Assert // 测试执行和断言阶段
    assertThatCode(() -> wrapper.delete(ANY_OBJECT_KEY, ANY_ETAG)) // 验证代码执行时抛出异常
        .isInstanceOf(ObjectStorageWrapperException.class); // 断言抛出的异常是ObjectStorageWrapperException类型
  }

  @Test // JUnit 5注解，标记此方法为测试方法
  public void deleteByPrefix_PrefixGiven_ShouldDeleteAllObjectsWithThePrefix() throws Exception { // 测试方法：验证当给定前缀时，应该删除所有匹配该前缀的对象
    // Arrange // 测试准备阶段
    String objectKey1 = ANY_PREFIX + "test1/object1"; // 定义第一个对象键，使用前缀
    String objectKey2 = ANY_PREFIX + "test1/object2"; // 定义第二个对象键，使用前缀
    String objectKey3 = ANY_PREFIX + "test2/object3"; // 定义第三个对象键，使用前缀

    S3Object s3Object1 = mock(S3Object.class); // 创建第一个S3对象的Mock
    S3Object s3Object2 = mock(S3Object.class); // 创建第二个S3对象的Mock
    S3Object s3Object3 = mock(S3Object.class); // 创建第三个S3对象的Mock
    when(s3Object1.key()).thenReturn(objectKey1); // 设置第一个对象的键返回值
    when(s3Object2.key()).thenReturn(objectKey2); // 设置第二个对象的键返回值
    when(s3Object3.key()).thenReturn(objectKey3); // 设置第三个对象的键返回值

    // Mock paginated responses with 2 pages // 模拟分页响应，共2页
    ListObjectsV2Response response1 = mock(ListObjectsV2Response.class); // 创建第一页响应的Mock
    ListObjectsV2Response response2 = mock(ListObjectsV2Response.class); // 创建第二页响应的Mock
    when(response1.contents()).thenReturn(Arrays.asList(s3Object1, s3Object2)); // 设置第一页包含前两个对象
    when(response2.contents()).thenReturn(Collections.singletonList(s3Object3)); // 设置第二页包含第三个对象

    // Mock the paginator // 模拟分页器
    ListObjectsV2Publisher paginator = mock(ListObjectsV2Publisher.class); // 创建分页发布器的Mock
    when(client.listObjectsV2Paginator(any(ListObjectsV2Request.class))).thenReturn(paginator); // 设置客户端返回分页发布器

    @SuppressWarnings("unchecked") // 抑制未检查类型转换的警告
    Consumer<ListObjectsV2Response> consumer = any(Consumer.class); // 创建任意消费者的匹配器
    when(paginator.subscribe(consumer)) // 设置分页发布器的订阅行为
        .thenAnswer( // 使用thenAnswer自定义订阅逻辑
            invocation -> { // lambda表达式，处理订阅调用
              Consumer<ListObjectsV2Response> actualConsumer = invocation.getArgument(0); // 获取实际的消费者
              actualConsumer.accept(response1); // 消费者接受第一页响应
              actualConsumer.accept(response2); // 消费者接受第二页响应
              return CompletableFuture.completedFuture(null); // 返回已完成的Future
            });

    DeleteObjectsResponse deleteObjectsResponse = mock(DeleteObjectsResponse.class); // 创建批量删除响应的Mock
    when(client.deleteObjects(any(DeleteObjectsRequest.class))) // 设置Mock客户端的deleteObjects方法行为
        .thenReturn(CompletableFuture.completedFuture(deleteObjectsResponse)); // 返回已完成的Future

    // Act // 测试执行阶段
    wrapper.deleteByPrefix(ANY_PREFIX); // 调用S3Wrapper的deleteByPrefix方法删除所有匹配前缀的对象

    // Assert // 测试断言阶段
    ArgumentCaptor<DeleteObjectsRequest> requestCaptor = // 创建删除请求参数捕获器
        ArgumentCaptor.forClass(DeleteObjectsRequest.class); // 用于捕获DeleteObjectsRequest类型的参数
    verify(client, org.mockito.Mockito.times(2)).deleteObjects(requestCaptor.capture()); // 验证客户端的deleteObjects方法被调用2次，并捕获请求

    // Verify that all objects were deleted across the two calls // 验证所有对象在两次调用中都被删除
    List<DeleteObjectsRequest> capturedRequests = requestCaptor.getAllValues(); // 获取所有捕获的请求
    assertThat(capturedRequests).hasSize(2); // 断言捕获了2个请求

    // First page: should delete object1 and object2 // 第一页：应该删除object1和object2
    DeleteObjectsRequest firstRequest = capturedRequests.get(0); // 获取第一个请求
    assertThat(firstRequest.bucket()).isEqualTo(BUCKET); // 断言第一个请求的存储桶匹配
    assertThat(firstRequest.delete().objects()).hasSize(2); // 断言第一个请求包含2个对象
    assertThat(firstRequest.delete().objects()) // 断言第一个请求的对象列表
        .extracting(ObjectIdentifier::key) // 提取所有对象的键
        .containsExactlyInAnyOrder(objectKey1, objectKey2); // 断言包含objectKey1和objectKey2，顺序不限

    // Second page: should delete object3 // 第二页：应该删除object3
    DeleteObjectsRequest secondRequest = capturedRequests.get(1); // 获取第二个请求
    assertThat(secondRequest.bucket()).isEqualTo(BUCKET); // 断言第二个请求的存储桶匹配
    assertThat(secondRequest.delete().objects()).hasSize(1); // 断言第二个请求包含1个对象
    assertThat(secondRequest.delete().objects()) // 断言第二个请求的对象列表
        .extracting(ObjectIdentifier::key) // 提取所有对象的键
        .containsExactly(objectKey3); // 断言只包含objectKey3
  }

  @Test // JUnit 5注解，标记此方法为测试方法
  public void deleteByPrefix_NoObjectsWithPrefix_ShouldDoNothing() throws Exception { // 测试方法：验证当没有对象匹配前缀时，应该不做任何操作
    // Arrange // 测试准备阶段
    // Mock paginated response with no objects // 模拟没有对象的分页响应
    ListObjectsV2Response response = mock(ListObjectsV2Response.class); // 创建响应的Mock
    when(response.contents()).thenReturn(Collections.emptyList()); // 设置响应内容为空列表

    // Mock the paginator // 模拟分页器
    ListObjectsV2Publisher paginator = mock(ListObjectsV2Publisher.class); // 创建分页发布器的Mock
    when(client.listObjectsV2Paginator(any(ListObjectsV2Request.class))).thenReturn(paginator); // 设置客户端返回分页发布器

    @SuppressWarnings("unchecked") // 抑制未检查类型转换的警告
    Consumer<ListObjectsV2Response> consumer = any(Consumer.class); // 创建任意消费者的匹配器
    when(paginator.subscribe(consumer)) // 设置分页发布器的订阅行为
        .thenAnswer( // 使用thenAnswer自定义订阅逻辑
            invocation -> { // lambda表达式，处理订阅调用
              Consumer<ListObjectsV2Response> actualConsumer = invocation.getArgument(0); // 获取实际的消费者
              actualConsumer.accept(response); // 消费者接受响应
              return CompletableFuture.completedFuture(null); // 返回已完成的Future
            });

    // Act // 测试执行阶段
    wrapper.deleteByPrefix(ANY_PREFIX); // 调用S3Wrapper的deleteByPrefix方法删除所有匹配前缀的对象

    // Assert // 测试断言阶段
    verify(client, org.mockito.Mockito.never()).deleteObjects(any(DeleteObjectsRequest.class)); // 验证客户端的deleteObjects方法从未被调用
  }

  @Test // JUnit 5注解，标记此方法为测试方法
  public void deleteByPrefix_S3ExceptionThrown_ShouldThrowObjectStorageWrapperException() { // 测试方法：验证当抛出S3异常时，应该抛出ObjectStorageWrapperException
    // Arrange // 测试准备阶段
    ListObjectsV2Publisher paginator = mock(ListObjectsV2Publisher.class); // 创建分页发布器的Mock
    when(client.listObjectsV2Paginator(any(ListObjectsV2Request.class))).thenReturn(paginator); // 设置客户端返回分页发布器

    CompletableFuture<Void> failedFuture = new CompletableFuture<>(); // 创建失败的Future对象
    failedFuture.completeExceptionally(S3Exception.builder().statusCode(500).build()); // 设置Future以500异常完成
    @SuppressWarnings("unchecked") // 抑制未检查类型转换的警告
    Consumer<ListObjectsV2Response> consumer = any(Consumer.class); // 创建任意消费者的匹配器
    when(paginator.subscribe(consumer)).thenReturn(failedFuture); // 设置分页发布器返回失败的Future

    // Act & Assert // 测试执行和断言阶段
    assertThatCode(() -> wrapper.deleteByPrefix(ANY_PREFIX)) // 验证代码执行时抛出异常
        .isInstanceOf(ObjectStorageWrapperException.class); // 断言抛出的异常是ObjectStorageWrapperException类型
  }

  @Test // JUnit 5注解，标记此方法为测试方法
  public void close_ShouldCloseTheClient() throws Exception { // 测试方法：验证关闭操作应该关闭客户端
    // Arrange // 测试准备阶段（无特殊准备）

    // Act // 测试执行阶段
    wrapper.close(); // 调用S3Wrapper的close方法关闭包装器

    // Assert // 测试断言阶段
    verify(client).close(); // 验证客户端的close方法被调用
  }
}