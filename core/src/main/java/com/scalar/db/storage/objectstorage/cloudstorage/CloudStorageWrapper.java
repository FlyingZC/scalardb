package com.scalar.db.storage.objectstorage.cloudstorage;

import com.google.cloud.WriteChannel;
import com.google.cloud.storage.Blob;
import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import com.google.cloud.storage.StorageBatch;
import com.google.cloud.storage.StorageException;
import com.google.cloud.storage.StorageOptions;
import com.google.common.annotations.VisibleForTesting;
import com.scalar.db.storage.objectstorage.ObjectStorageWrapper;
import com.scalar.db.storage.objectstorage.ObjectStorageWrapperException;
import com.scalar.db.storage.objectstorage.ObjectStorageWrapperResponse;
import com.scalar.db.storage.objectstorage.PreconditionFailedException;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe
public class CloudStorageWrapper implements ObjectStorageWrapper { // CloudStorageWrapper类：Google Cloud Storage的包装器实现，提供对象存储的基础操作，支持并发访问，用于在scalardb框架中作为对象存储后端
  // Batch API has a limit of 100 operations per request
  public static final int BATCH_DELETE_SIZE_LIMIT = 100; // 批量删除操作的大小限制常量，Google Cloud Storage Batch API每次请求最多支持100个操作

  private final Storage storage; // Google Cloud Storage客户端实例，用于执行所有存储操作，是线程安全的
  private final String bucket; // Google Cloud Storage存储桶名称，所有对象都存储在此桶中
  private final Integer parallelUploadBlockSizeInBytes; // 并行上传时的块大小（字节），用于优化大文件上传性能，可为null表示未配置

  public CloudStorageWrapper(CloudStorageConfig config) { // 构造函数：根据配置初始化CloudStorageWrapper实例，设置存储客户端、桶名和上传块大小
    storage = // 使用StorageOptions构建器创建Storage客户端实例，设置项目ID和凭证
        StorageOptions.newBuilder()
            .setProjectId(config.getProjectId()) // 从配置中获取Google Cloud项目ID
            .setCredentials(config.getCredentials()) // 从配置中获取认证凭证
            .build() // 构建StorageOptions对象
            .getService(); // 获取Storage服务实例
    bucket = config.getBucket(); // 从配置中获取存储桶名称
    parallelUploadBlockSizeInBytes = config.getParallelUploadBlockSizeInBytes().orElse(null); // 从配置中获取并行上传块大小，如果未配置则设为null
  }

  @VisibleForTesting // 标记为测试可见，允许测试类直接访问此构造函数
  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告，允许在测试中直接传入Storage实例
  public CloudStorageWrapper(CloudStorageConfig config, Storage storage) { // 测试用构造函数：允许传入自定义的Storage实例用于单元测试
    this.storage = storage; // 使用传入的Storage实例，便于测试时注入Mock对象
    this.bucket = config.getBucket(); // 从配置中获取存储桶名称
    parallelUploadBlockSizeInBytes = config.getParallelUploadBlockSizeInBytes().orElse(null); // 从配置中获取并行上传块大小，如果未配置则设为null
  }

  @Override
  public Optional<ObjectStorageWrapperResponse> get(String key) // 根据键获取对象，返回包含对象内容和版本的包装响应，如果对象不存在则返回Optional.empty()
      throws ObjectStorageWrapperException {
    try {
      Blob blob = storage.get(BlobId.of(bucket, key)); // 从指定桶中获取指定键的Blob对象
      if (blob == null) { // 检查Blob对象是否存在
        return Optional.empty(); // 如果Blob不存在，返回空的Optional
      }
      String payload = new String(blob.getContent(), StandardCharsets.UTF_8); // 将Blob内容转换为UTF-8编码的字符串
      String generation = String.valueOf(blob.getGeneration()); // 获取Blob的代数（版本号）并转换为字符串
      return Optional.of(new ObjectStorageWrapperResponse(payload, generation)); // 返回包含内容和代数的ObjectStorageWrapperResponse对象
    } catch (Exception e) { // 捕获所有可能的异常
      throw new ObjectStorageWrapperException( // 抛出对象存储包装器异常
          String.format("Failed to get the object with key '%s'", key), e); // 格式化错误消息，包含失败的键名
    }
  }

  @Override
  public Set<String> getKeys(String prefix) throws ObjectStorageWrapperException { // 根据前缀获取所有匹配的键集合，用于批量查询对象
    try {
      Iterable<Blob> blobs = // 获取指定前缀的所有Blob对象
          storage.list(bucket, Storage.BlobListOption.prefix(prefix)).iterateAll(); // 列出桶中所有以指定前缀开头的Blob
      return StreamSupport.stream(blobs.spliterator(), false) // 将Iterable转换为Stream进行流式处理
          .map(Blob::getName) // 从每个Blob中提取其名称（键）
          .collect(Collectors.toSet()); // 将所有键收集到Set集合中返回
    } catch (Exception e) { // 捕获所有可能的异常
      throw new ObjectStorageWrapperException( // 抛出对象存储包装器异常
          String.format("Failed to get the object keys with prefix '%s'", prefix), e); // 格式化错误消息，包含失败的前缀
    }
  }

  @Override
  public void insert(String key, String object) throws ObjectStorageWrapperException { // 插入新对象，如果键已存在则抛出PreconditionFailedException，实现幂等性保证
    try {
      Storage.BlobWriteOption precondition = Storage.BlobWriteOption.doesNotExist(); // 设置前置条件：对象必须不存在
      writeData(key, object, precondition); // 调用writeData方法写入数据，应用前置条件
    } catch (StorageException e) { // 捕获存储异常
      if (e.getCode() == CloudStorageErrorCode.PRECONDITION_FAILED.get()) { // 检查错误码是否为前置条件失败
        throw new PreconditionFailedException( // 抛出前置条件失败异常
            String.format( // 格式化错误消息
                "Failed to insert the object with key '%s' due to precondition failure", key), // 说明因前置条件失败导致插入失败
            e); // 传递原始异常
      }
      throw new ObjectStorageWrapperException( // 抛出对象存储包装器异常
          String.format("Failed to insert the object with key '%s'", key), e); // 格式化错误消息，包含失败的键名
    } catch (Exception e) { // 捕获其他所有异常
      throw new ObjectStorageWrapperException( // 抛出对象存储包装器异常
          String.format("Failed to insert the object with key '%s'", key), e); // 格式化错误消息，包含失败的键名
    }
  }

  @Override
  public void update(String key, String object, String version) // 更新现有对象，使用版本号进行乐观并发控制，确保只更新指定版本的对象
      throws ObjectStorageWrapperException {
    try {
      Storage.BlobWriteOption precondition = // 设置前置条件：对象的代数必须匹配指定的版本号
          Storage.BlobWriteOption.generationMatch(Long.parseLong(version)); // 将版本字符串解析为长整型作为代数匹配条件
      writeData(key, object, precondition); // 调用writeData方法写入数据，应用前置条件
    } catch (StorageException e) { // 捕获存储异常
      if (e.getCode() == CloudStorageErrorCode.PRECONDITION_FAILED.get()) { // 检查错误码是否为前置条件失败
        throw new PreconditionFailedException( // 抛出前置条件失败异常
            String.format( // 格式化错误消息
                "Failed to update the object with key '%s' due to precondition failure", key), // 说明因前置条件失败导致更新失败
            e); // 传递原始异常
      }
      throw new ObjectStorageWrapperException( // 抛出对象存储包装器异常
          String.format("Failed to update the object with key '%s'", key), e); // 格式化错误消息，包含失败的键名
    } catch (Exception e) { // 捕获其他所有异常
      throw new ObjectStorageWrapperException( // 抛出对象存储包装器异常
          String.format("Failed to update the object with key '%s'", key), e); // 格式化错误消息，包含失败的键名
    }
  }

  @Override
  public void delete(String key) throws ObjectStorageWrapperException { // 删除指定键的对象，如果对象不存在则抛出PreconditionFailedException
    try {
      if (!storage.delete(BlobId.of(bucket, key))) { // 尝试删除指定键的Blob，如果返回false表示删除失败
        throw new PreconditionFailedException( // 抛出前置条件失败异常
            String.format( // 格式化错误消息
                "Failed to delete the object with key '%s' due to precondition failure", key)); // 说明因前置条件失败导致删除失败
      }
    } catch (PreconditionFailedException e) { // 捕获前置条件失败异常
      throw e; // 重新抛出该异常
    } catch (Exception e) { // 捕获其他所有异常
      throw new ObjectStorageWrapperException( // 抛出对象存储包装器异常
          String.format("Failed to delete the object with key '%s'", key), e); // 格式化错误消息，包含失败的键名
    }
  }

  @Override
  public void delete(String key, String version) throws ObjectStorageWrapperException { // 根据键和版本号删除对象，使用版本号进行乐观并发控制
    try {
      if (!storage.delete( // 尝试删除指定键和代数的Blob
          BlobId.of(bucket, key), // 创建BlobId对象
          Storage.BlobSourceOption.generationMatch(Long.parseLong(version)))) { // 设置代数匹配前置条件，将版本字符串解析为长整型
        throw new PreconditionFailedException( // 如果删除失败，抛出前置条件失败异常
            String.format( // 格式化错误消息
                "Failed to delete the object with key '%s' due to precondition failure", key)); // 说明因前置条件失败导致删除失败
      }
    } catch (PreconditionFailedException e) { // 捕获前置条件失败异常
      throw e; // 重新抛出该异常
    } catch (StorageException e) { // 捕获存储异常
      if (e.getCode() == CloudStorageErrorCode.PRECONDITION_FAILED.get()) { // 检查错误码是否为前置条件失败
        throw new PreconditionFailedException( // 抛出前置条件失败异常
            String.format( // 格式化错误消息
                "Failed to delete the object with key '%s' due to precondition failure", key), // 说明因前置条件失败导致删除失败
            e); // 传递原始异常
      }
      throw new ObjectStorageWrapperException( // 抛出对象存储包装器异常
          String.format("Failed to delete the object with key '%s'", key), e); // 格式化错误消息，包含失败的键名
    } catch (Exception e) { // 捕获其他所有异常
      throw new ObjectStorageWrapperException( // 抛出对象存储包装器异常
          String.format("Failed to delete the object with key '%s'", key), e); // 格式化错误消息，包含失败的键名
    }
  }

  @Override
  public void deleteByPrefix(String prefix) throws ObjectStorageWrapperException { // 根据前缀批量删除所有匹配的对象，使用Batch API分批处理以提高效率
    try {
      // Collect all blob IDs with the specified prefix
      Iterable<Blob> blobs = // 获取指定前缀的所有Blob对象
          storage.list(bucket, Storage.BlobListOption.prefix(prefix)).iterateAll(); // 列出桶中所有以指定前缀开头的Blob
      List<BlobId> blobIds = // 将Blob对象转换为BlobId列表
          StreamSupport.stream(blobs.spliterator(), false) // 将Iterable转换为Stream进行流式处理
              .map(blob -> BlobId.of(bucket, blob.getName())) // 从每个Blob中提取名称并创建BlobId对象
              .collect(Collectors.toList()); // 将所有BlobId收集到List中
      // Delete blobs in batches
      for (int i = 0; i < blobIds.size(); i += BATCH_DELETE_SIZE_LIMIT) { // 循环处理BlobId列表，每次处理BATCH_DELETE_SIZE_LIMIT个
        int endIndex = Math.min(i + BATCH_DELETE_SIZE_LIMIT, blobIds.size()); // 计算当前批次的结束索引，防止越界
        List<BlobId> batch = blobIds.subList(i, endIndex); // 获取当前批次的BlobId子列表
        StorageBatch storageBatch = storage.batch(); // 创建StorageBatch对象用于批量操作
        for (BlobId blobId : batch) { // 遍历当前批次的所有BlobId
          storageBatch.delete(blobId); // 将每个BlobId添加到批量删除操作中
        }
        storageBatch.submit(); // 提交批量删除操作，执行实际的删除
      }
    } catch (Exception e) { // 捕获所有可能的异常
      throw new ObjectStorageWrapperException( // 抛出对象存储包装器异常
          String.format("Failed to delete the objects with prefix '%s'", prefix), e); // 格式化错误消息，包含失败的前缀
    }
  }

  @Override
  public void close() throws ObjectStorageWrapperException { // 关闭存储包装器，释放资源
    try {
      storage.close(); // 关闭Storage客户端，释放底层连接和资源
    } catch (Exception e) { // 捕获所有可能的异常
      throw new ObjectStorageWrapperException("Failed to close the storage wrapper", e); // 抛出对象存储包装器异常，说明关闭失败
    }
  }

  private void writeData(String key, String object, Storage.BlobWriteOption precondition) // 私有方法：将数据写入指定的Blob，应用前置条件，支持并行上传优化
      throws IOException {
    byte[] data = object.getBytes(StandardCharsets.UTF_8); // 将对象字符串转换为UTF-8编码的字节数组
    BlobInfo blobInfo = BlobInfo.newBuilder(BlobId.of(bucket, key)).build(); // 创建BlobInfo对象，指定桶名和键

    try (WriteChannel writer = storage.writer(blobInfo, precondition)) { // 创建写入通道，应用前置条件，使用try-with-resources确保自动关闭
      if (parallelUploadBlockSizeInBytes != null) { // 检查是否配置了并行上传块大小
        writer.setChunkSize(parallelUploadBlockSizeInBytes); // 设置写入通道的块大小，用于优化大文件上传性能
      }
      ByteBuffer buffer = ByteBuffer.wrap(data); // 将字节数组包装到ByteBuffer中
      while (buffer.hasRemaining()) { // 循环直到缓冲区中的所有数据都被写入
        writer.write(buffer); // 将缓冲区中的数据写入写入通道
      }
    }
  }
}