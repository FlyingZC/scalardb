package com.scalar.db.storage.objectstorage.s3;

import com.google.common.annotations.VisibleForTesting;
import com.scalar.db.storage.objectstorage.ConflictOccurredException;
import com.scalar.db.storage.objectstorage.ObjectStorageWrapper;
import com.scalar.db.storage.objectstorage.ObjectStorageWrapperException;
import com.scalar.db.storage.objectstorage.ObjectStorageWrapperResponse;
import com.scalar.db.storage.objectstorage.PreconditionFailedException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import javax.annotation.concurrent.ThreadSafe;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.async.AsyncRequestBody;
import software.amazon.awssdk.core.async.AsyncResponseTransformer;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;
import software.amazon.awssdk.http.crt.AwsCrtAsyncHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3AsyncClient;
import software.amazon.awssdk.services.s3.model.Delete;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectsRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ObjectIdentifier;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.multipart.MultipartConfiguration;

@ThreadSafe
public class S3Wrapper implements ObjectStorageWrapper { // S3对象存储包装器实现类，提供对Amazon S3服务的异步访问封装，实现ObjectStorageWrapper接口以支持scalardb框架的对象存储操作
  // DeleteObjects API has a limit of 1000 objects per request
  public static final int BATCH_DELETE_SIZE_LIMIT = 1000; // 批量删除操作的最大对象数限制，AWS S3 DeleteObjects API单次请求最多支持删除1000个对象

  private final S3AsyncClient client; // AWS S3异步客户端实例，用于执行所有S3操作，线程安全
  private final String bucket; // S3存储桶名称，所有对象操作都在此存储桶内进行

  public S3Wrapper(S3Config config) { // 构造函数，根据配置创建S3包装器，初始化异步客户端和连接参数
    AwsCrtAsyncHttpClient.Builder httpClientBuilder = AwsCrtAsyncHttpClient.builder(); // 创建AWS CRT异步HTTP客户端构建器，使用CRT实现高性能异步IO
    if (config.getParallelUploadMaxParallelism().isPresent()) { // 检查配置中是否设置了最大并行上传数
      httpClientBuilder.maxConcurrency(config.getParallelUploadMaxParallelism().get()); // 设置HTTP客户端的最大并发连接数，控制并行上传的上限
    }
    MultipartConfiguration.Builder multipartConfigBuilder = MultipartConfiguration.builder(); // 创建分片上传配置构建器，用于配置大文件分片上传参数
    if (config.getParallelUploadBlockSizeInBytes().isPresent()) { // 检查配置中是否设置了分片大小
      multipartConfigBuilder.minimumPartSizeInBytes( // 设置分片上传的最小分片大小，小于此大小的对象不会分片
          config.getParallelUploadBlockSizeInBytes().get());
    }
    ClientOverrideConfiguration.Builder overrideConfigBuilder = // 创建客户端覆盖配置构建器，用于自定义客户端行为
        ClientOverrideConfiguration.builder();
    if (config.getRequestTimeoutInSeconds().isPresent()) { // 检查配置中是否设置了请求超时时间
      overrideConfigBuilder.apiCallTimeout( // 设置API调用的超时时间，防止长时间阻塞
          Duration.ofSeconds(config.getRequestTimeoutInSeconds().get()));
    }

    this.client = // 构建并初始化S3异步客户端，配置区域、凭证、HTTP客户端、分片配置和超时设置
        S3AsyncClient.builder()
            .region(Region.of(config.getRegion())) // 设置AWS区域，如us-east-1
            .credentialsProvider( // 配置静态凭证提供者，使用用户名和密码创建基本凭证
                StaticCredentialsProvider.create(
                    AwsBasicCredentials.create(config.getUsername(), config.getPassword())))
            .httpClientBuilder(httpClientBuilder) // 设置自定义的HTTP客户端构建器
            .multipartConfiguration(multipartConfigBuilder.build()) // 应用分片上传配置
            .overrideConfiguration(overrideConfigBuilder.build()) // 应用客户端覆盖配置
            .build(); // 构建最终的S3异步客户端实例
    this.bucket = config.getBucket(); // 保存配置的存储桶名称
  }

  @VisibleForTesting
  S3Wrapper(S3Config config, S3AsyncClient client) { // 测试用构造函数，允许注入模拟的S3客户端进行单元测试
    this.client = client; // 使用注入的S3客户端实例
    this.bucket = config.getBucket(); // 保存配置的存储桶名称
  }

  @Override
  public Optional<ObjectStorageWrapperResponse> get(String key) // 根据键获取对象，返回包含数据和ETag的响应包装器，对象不存在时返回空Optional
      throws ObjectStorageWrapperException {
    try {
      ResponseBytes<GetObjectResponse> response = // 异步获取S3对象并将其转换为字节数组响应，阻塞等待结果
          client
              .getObject(
                  GetObjectRequest.builder().bucket(bucket).key(key).build(), // 构建获取对象请求，指定存储桶和键
                  AsyncResponseTransformer.toBytes()) // 使用异步响应转换器将响应转换为字节数组
              .join(); // 阻塞等待异步操作完成
      String data = response.asUtf8String(); // 将字节数组响应转换为UTF-8字符串格式的对象数据
      String eTag = response.response().eTag(); // 从响应中提取ETag（实体标签），用于版本控制和一致性校验
      return Optional.of(new ObjectStorageWrapperResponse(data, eTag)); // 返回包含数据和ETag的对象存储包装器响应
    } catch (Exception e) { // 捕获所有异常
      Optional<S3Exception> s3Exception = findS3Exception(e); // 从异常链中查找S3异常
      if (s3Exception.isPresent()) { // 如果找到S3异常
        if (s3Exception.get().statusCode() == S3ErrorCode.NOT_FOUND.get()) { // 检查HTTP状态码是否为404（未找到）
          return Optional.empty(); // 对象不存在，返回空Optional
        }
      }
      throw new ObjectStorageWrapperException( // 抛出对象存储包装器异常，包装原始异常
          String.format("Failed to get the object with key '%s'", key), e); // 格式化错误消息，包含失败的键
    }
  }

  @Override
  public Set<String> getKeys(String prefix) throws ObjectStorageWrapperException { // 获取指定前缀的所有对象键集合，用于批量查询或范围查询
    try {
      List<String> keys = new ArrayList<>(); // 创建列表用于存储收集到的对象键

      client
          .listObjectsV2Paginator( // 使用分页器列出所有匹配前缀的对象，自动处理分页逻辑
              ListObjectsV2Request.builder().bucket(bucket).prefix(prefix).build()) // 构建列出对象请求，指定存储桶和前缀过滤
          .subscribe(response -> response.contents().forEach(s3Object -> keys.add(s3Object.key()))) // 订阅分页响应，将每个对象的键添加到列表
          .join(); // 阻塞等待所有分页处理完成

      return new HashSet<>(keys); // 将键列表转换为HashSet返回，去重并提供快速查找
    } catch (Exception e) { // 捕获所有异常
      throw new ObjectStorageWrapperException( // 抛出对象存储包装器异常
          String.format("Failed to get the object keys with prefix: '%s'", prefix), e); // 格式化错误消息，包含失败的前缀
    }
  }

  @Override
  public void insert(String key, String object) throws ObjectStorageWrapperException { // 插入新对象，使用条件写入确保键不存在，实现幂等性
    try {
      client
          .putObject(
              PutObjectRequest.builder().bucket(bucket).key(key).ifNoneMatch("*").build(), // 构建PUT请求，ifNoneMatch("*")确保对象不存在时才写入
              AsyncRequestBody.fromString(object)) // 将字符串对象转换为异步请求体
          .join(); // 阻塞等待写入完成
    } catch (Exception e) { // 捕获所有异常
      Throwable cause = e.getCause(); // 获取异常的根本原因
      if (cause instanceof S3Exception) { // 检查是否为S3异常
        Optional<S3Exception> s3Exception = findS3Exception(e); // 从异常链中查找S3异常
        if (s3Exception.isPresent()) { // 如果找到S3异常
          if (s3Exception.get().statusCode() == S3ErrorCode.CONFLICT.get()) { // 检查状态码是否为409（冲突）
            throw new ConflictOccurredException( // 抛出冲突异常，表示对象已存在
                String.format("Failed to insert the object with key '%s' due to conflict", key), // 格式化错误消息
                s3Exception.get()); // 包含原始S3异常
          }
          if (s3Exception.get().statusCode() == S3ErrorCode.PRECONDITION_FAILED.get()) { // 检查状态码是否为412（前置条件失败）
            throw new PreconditionFailedException( // 抛出前置条件失败异常
                String.format(
                    "Failed to insert the object with key '%s' due to precondition failure", key), // 格式化错误消息
                s3Exception.get()); // 包含原始S3异常
          }
        }
      }
      throw new ObjectStorageWrapperException( // 抛出通用对象存储包装器异常
          String.format("Failed to insert the object with key '%s'", key), e); // 格式化错误消息，包含失败的键
    }
  }

  @Override
  public void update(String key, String object, String version) // 更新现有对象，使用ETag版本号进行乐观并发控制，确保更新的是指定版本
      throws ObjectStorageWrapperException {
    try {
      client
          .putObject(
              PutObjectRequest.builder().bucket(bucket).key(key).ifMatch(version).build(), // 构建PUT请求，ifMatch确保只更新匹配指定ETag版本的对象
              AsyncRequestBody.fromString(object)) // 将字符串对象转换为异步请求体
          .join(); // 阻塞等待更新完成
    } catch (Exception e) { // 捕获所有异常
      Throwable cause = e.getCause(); // 获取异常的根本原因
      if (cause instanceof S3Exception) { // 检查是否为S3异常
        Optional<S3Exception> s3Exception = findS3Exception(e); // 从异常链中查找S3异常
        if (s3Exception.isPresent()) { // 如果找到S3异常
          if (s3Exception.get().statusCode() == S3ErrorCode.CONFLICT.get()) { // 检查状态码是否为409（冲突）
            throw new ConflictOccurredException( // 抛出冲突异常，表示版本冲突
                String.format("Failed to update the object with key '%s' due to conflict", key), // 格式化错误消息
                s3Exception.get()); // 包含原始S3异常
          }
          if (s3Exception.get().statusCode() == S3ErrorCode.NOT_FOUND.get() // 检查状态码是否为404（对象不存在）
              || s3Exception.get().statusCode() == S3ErrorCode.PRECONDITION_FAILED.get()) { // 或412（版本不匹配）
            throw new PreconditionFailedException( // 抛出前置条件失败异常
                String.format(
                    "Failed to update the object with key '%s' due to precondition failure", key), // 格式化错误消息
                s3Exception.get()); // 包含原始S3异常
          }
        }
      }
      throw new ObjectStorageWrapperException( // 抛出通用对象存储包装器异常
          String.format("Failed to update the object with key '%s'", key), e); // 格式化错误消息，包含失败的键
    }
  }

  @Override
  public void delete(String key) throws ObjectStorageWrapperException { // 删除对象，使用条件删除确保对象存在，实现幂等性
    try {
      client
          .deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).ifMatch("*").build()) // 构建删除请求，ifMatch("*")确保对象存在时才删除
          .join(); // 阻塞等待删除完成
    } catch (Exception e) { // 捕获所有异常
      Throwable cause = e.getCause(); // 获取异常的根本原因
      if (cause instanceof S3Exception) { // 检查是否为S3异常
        Optional<S3Exception> s3Exception = findS3Exception(e); // 从异常链中查找S3异常
        if (s3Exception.isPresent()) { // 如果找到S3异常
          if (s3Exception.get().statusCode() == S3ErrorCode.CONFLICT.get()) { // 检查状态码是否为409（冲突）
            throw new ConflictOccurredException( // 抛出冲突异常
                String.format("Failed to delete the object with key '%s' due to conflict", key), // 格式化错误消息
                s3Exception.get()); // 包含原始S3异常
          }
          if (s3Exception.get().statusCode() == S3ErrorCode.NOT_FOUND.get()) { // 检查状态码是否为404（对象不存在）
            throw new PreconditionFailedException( // 抛出前置条件失败异常
                String.format(
                    "Failed to delete the object with key '%s' due to precondition failure", key), // 格式化错误消息
                s3Exception.get()); // 包含原始S3异常
          }
        }
      }
      throw new ObjectStorageWrapperException( // 抛出通用对象存储包装器异常
          String.format("Failed to delete the object with key '%s'", key), e); // 格式化错误消息，包含失败的键
    }
  }

  @Override
  public void delete(String key, String version) throws ObjectStorageWrapperException { // 删除指定版本的对象，使用ETag版本号进行精确删除
    try {
      client
          .deleteObject(
              DeleteObjectRequest.builder().bucket(bucket).key(key).ifMatch(version).build()) // 构建删除请求，ifMatch确保只删除匹配指定ETag版本的对象
          .join(); // 阻塞等待删除完成
    } catch (Exception e) { // 捕获所有异常
      Throwable cause = e.getCause(); // 获取异常的根本原因
      if (cause instanceof S3Exception) { // 检查是否为S3异常
        Optional<S3Exception> s3Exception = findS3Exception(e); // 从异常链中查找S3异常
        if (s3Exception.isPresent()) { // 如果找到S3异常
          if (s3Exception.get().statusCode() == S3ErrorCode.CONFLICT.get()) { // 检查状态码是否为409（冲突）
            throw new ConflictOccurredException( // 抛出冲突异常
                String.format("Failed to delete the object with key '%s' due to conflict", key), // 格式化错误消息
                s3Exception.get()); // 包含原始S3异常
          }
          if (s3Exception.get().statusCode() == S3ErrorCode.NOT_FOUND.get() // 检查状态码是否为404（对象不存在）
              || s3Exception.get().statusCode() == S3ErrorCode.PRECONDITION_FAILED.get()) { // 或412（版本不匹配）
            throw new PreconditionFailedException( // 抛出前置条件失败异常
                String.format(
                    "Failed to delete the object with key '%s' due to precondition failure", key), // 格式化错误消息
                s3Exception.get()); // 包含原始S3异常
          }
        }
      }
      throw new ObjectStorageWrapperException( // 抛出通用对象存储包装器异常
          String.format("Failed to delete the object with key '%s'", key), e); // 格式化错误消息，包含失败的键
    }
  }

  @Override
  public void deleteByPrefix(String prefix) throws ObjectStorageWrapperException { // 根据前缀批量删除所有匹配的对象，使用分页和批量删除优化性能
    try {
      client
          .listObjectsV2Paginator( // 使用分页器列出所有匹配前缀的对象
              ListObjectsV2Request.builder().bucket(bucket).prefix(prefix).build()) // 构建列出对象请求，指定存储桶和前缀过滤
          .subscribe(
              response -> { // 订阅每个分页响应
                if (!response.contents().isEmpty()) { // 检查当前页是否包含对象
                  List<ObjectIdentifier> pageObjects = new ArrayList<>(); // 创建列表存储当前页的对象标识符
                  // Collect all objects from this page
                  response
                      .contents()
                      .forEach(
                          s3Object ->
                              pageObjects.add(
                                  ObjectIdentifier.builder().key(s3Object.key()).build())); // 遍历当前页的所有对象，构建对象标识符并添加到列表
                  // Delete objects from this page in batches
                  for (int i = 0; i < pageObjects.size(); i += BATCH_DELETE_SIZE_LIMIT) { // 按批量大小限制遍历对象列表
                    int endIndex = Math.min(i + BATCH_DELETE_SIZE_LIMIT, pageObjects.size()); // 计算当前批次的结束索引，防止越界
                    List<ObjectIdentifier> batch = pageObjects.subList(i, endIndex); // 提取当前批次的对象标识符子列表
                    client
                        .deleteObjects(
                            DeleteObjectsRequest.builder()
                                .bucket(bucket) // 设置存储桶
                                .delete(Delete.builder().objects(batch).build()) // 构建删除请求，包含批次对象
                                .build())
                        .join(); // 阻塞等待批量删除完成
                  }
                }
              })
          .join(); // 阻塞等待所有分页处理和删除操作完成
    } catch (Exception e) { // 捕获所有异常
      throw new ObjectStorageWrapperException( // 抛出对象存储包装器异常
          String.format("Failed to delete the objects with prefix '%s'", prefix), e); // 格式化错误消息，包含失败的前缀
    }
  }

  @Override
  public void close() throws ObjectStorageWrapperException { // 关闭S3客户端，释放资源
    try {
      client.close(); // 关闭异步S3客户端，释放底层HTTP连接和资源
    } catch (Exception e) { // 捕获所有异常
      throw new ObjectStorageWrapperException("Failed to close the storage wrapper", e); // 抛出对象存储包装器异常
    }
  }

  private Optional<S3Exception> findS3Exception(Throwable throwable) { // 从异常链中递归查找S3异常，用于提取S3特定的错误信息
    Throwable current = throwable; // 从当前异常开始遍历
    while (current != null) { // 遍历异常链
      if (current instanceof S3Exception) { // 检查当前异常是否为S3异常
        return Optional.of((S3Exception) current); // 返回找到的S3异常
      }
      current = current.getCause(); // 移动到下一个原因异常
    }
    return Optional.empty(); // 未找到S3异常，返回空Optional
  }
}