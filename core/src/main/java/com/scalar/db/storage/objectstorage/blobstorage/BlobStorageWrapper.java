package com.scalar.db.storage.objectstorage.blobstorage;

import com.azure.core.http.HttpHeaderName;
import com.azure.core.util.BinaryData;
import com.azure.storage.blob.BlobClient;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.BlobServiceClientBuilder;
import com.azure.storage.blob.models.BlobDownloadContentResponse;
import com.azure.storage.blob.models.BlobErrorCode;
import com.azure.storage.blob.models.BlobItem;
import com.azure.storage.blob.models.BlobRequestConditions;
import com.azure.storage.blob.models.BlobStorageException;
import com.azure.storage.blob.models.ListBlobsOptions;
import com.azure.storage.blob.models.ParallelTransferOptions;
import com.azure.storage.blob.options.BlobParallelUploadOptions;
import com.azure.storage.common.StorageSharedKeyCredential;
import com.scalar.db.storage.objectstorage.ObjectStorageWrapper;
import com.scalar.db.storage.objectstorage.ObjectStorageWrapperException;
import com.scalar.db.storage.objectstorage.ObjectStorageWrapperResponse;
import com.scalar.db.storage.objectstorage.PreconditionFailedException;
import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe // 线程安全注解，表示该类是线程安全的，可以在多线程环境下安全使用
public class BlobStorageWrapper implements ObjectStorageWrapper { // Blob存储包装器类，实现了ObjectStorageWrapper接口，用于封装Azure Blob Storage的底层操作，提供统一的对象存储访问接口
  private final BlobContainerClient client; // Azure Blob容器客户端，用于执行Blob存储操作的核心客户端对象，负责与指定的容器进行交互
  private final Duration requestTimeoutInSeconds; // 请求超时时间配置，用于设置所有Blob存储操作的超时时长，防止长时间阻塞
  private final ParallelTransferOptions parallelTransferOptions; // 并行传输选项配置，用于优化大文件上传性能，包括块大小、并行度和阈值设置

  public BlobStorageWrapper(BlobStorageConfig config) { // 构造函数，接收BlobStorageConfig配置对象，初始化Blob存储包装器的所有必要组件
    this.client = // 初始化Blob容器客户端，通过配置参数构建完整的客户端连接链路
        new BlobServiceClientBuilder() // 创建Blob服务客户端构建器，用于配置和构建Azure Blob Storage服务客户端
            .endpoint(config.getEndpoint()) // 设置Blob存储服务的端点地址，指定要连接的Azure Blob Storage服务URL
            .credential(new StorageSharedKeyCredential(config.getUsername(), config.getPassword())) // 设置访问凭证，使用共享密钥认证方式，传入用户名和密码进行身份验证
            .buildClient() // 构建Blob服务客户端，完成所有配置后创建实际的客户端实例
            .getBlobContainerClient(config.getBucket()); // 获取指定容器名称的Blob容器客户端，用于操作特定的存储容器
    this.requestTimeoutInSeconds = // 初始化请求超时时间，从配置中读取并转换为Duration对象，如果未配置则为null
        config.getRequestTimeoutInSeconds().map(Duration::ofSeconds).orElse(null); // 将秒数转换为Duration对象，如果配置不存在则返回null表示使用默认超时
    this.parallelTransferOptions = new ParallelTransferOptions(); // 初始化并行传输选项对象，用于配置大文件上传的并行传输参数
    if (config.getParallelUploadBlockSizeInBytes().isPresent()) { // 检查是否配置了并行上传的块大小，如果配置了则进行设置
      parallelTransferOptions.setBlockSizeLong(config.getParallelUploadBlockSizeInBytes().get()); // 设置并行上传时每个块的大小（字节），影响上传性能和内存使用
    }
    if (config.getParallelUploadMaxParallelism().isPresent()) { // 检查是否配置了最大并行度，如果配置了则进行设置
      parallelTransferOptions.setMaxConcurrency(config.getParallelUploadMaxParallelism().get()); // 设置并行上传的最大并发数，控制同时上传的块数量
    }
    if (config.getParallelUploadThresholdInBytes().isPresent()) { // 检查是否配置了并行上传的阈值，如果配置了则进行设置
      parallelTransferOptions.setMaxSingleUploadSizeLong( // 设置单次上传的最大大小阈值，超过此大小的文件将使用并行上传
          config.getParallelUploadThresholdInBytes().get()); // 从配置中获取阈值大小，用于决定是否启用并行上传策略
    }
  }

  @Override
  public Optional<ObjectStorageWrapperResponse> get(String key) // 根据指定的key获取对象数据，返回包含数据和ETag的包装器响应对象，如果对象不存在则返回空Optional
      throws ObjectStorageWrapperException { // 声明可能抛出对象存储包装器异常，表示获取操作可能失败
    try { // 开始异常捕获块，处理Blob存储操作可能抛出的异常
      BlobClient blobClient = client.getBlobClient(key); // 根据key获取对应的Blob客户端对象，用于操作特定的Blob
      BlobDownloadContentResponse response = // 下载Blob内容并获取响应，包含数据和元数据信息
          blobClient.downloadContentWithResponse(null, null, requestTimeoutInSeconds, null); // 执行下载操作，使用配置的超时时间，其他参数使用默认值
      String data = response.getValue().toString(); // 从响应中提取Blob数据内容并转换为字符串形式
      String eTag = response.getHeaders().getValue(HttpHeaderName.ETAG); // 从响应头中提取ETag值，用于版本控制和并发控制
      return Optional.of(new ObjectStorageWrapperResponse(data, eTag)); // 将数据和ETag封装到包装器响应对象中，返回包含结果的Optional
    } catch (BlobStorageException e) { // 捕获Blob存储特定异常，处理Blob操作失败的情况
      if (e.getErrorCode().equals(BlobErrorCode.BLOB_NOT_FOUND)) { // 检查错误码是否为Blob不存在，如果是则返回空Optional
        return Optional.empty(); // 返回空的Optional，表示请求的Blob对象不存在
      }
      throw new ObjectStorageWrapperException( // 抛出对象存储包装器异常，包装原始异常信息
          String.format("Failed to get the object with key '%s'", key), e); // 格式化错误消息，包含失败的key信息，便于调试和日志记录
    } catch (Exception e) { // 捕获其他通用异常，处理非Blob存储特定的错误情况
      throw new ObjectStorageWrapperException( // 抛出对象存储包装器异常，包装原始异常信息
          String.format("Failed to get the object with key '%s'", key), e); // 格式化错误消息，包含失败的key信息，便于调试和日志记录
    }
  }

  @Override
  public Set<String> getKeys(String prefix) throws ObjectStorageWrapperException { // 根据指定的前缀获取所有匹配的Blob对象key集合，用于列出指定前缀下的所有对象
    try { // 开始异常捕获块，处理Blob存储操作可能抛出的异常
      return client.listBlobs(new ListBlobsOptions().setPrefix(prefix), requestTimeoutInSeconds) // 列出指定前缀下的所有Blob，使用配置的超时时间
          .stream() // 将Blob列表转换为流，便于进行流式操作和转换
          .map(BlobItem::getName) // 将每个BlobItem映射为其名称（key），提取Blob对象的标识符
          .collect(Collectors.toSet()); // 将流收集为Set集合，确保返回的key集合不包含重复项
    } catch (Exception e) { // 捕获通用异常，处理列出操作失败的情况
      throw new ObjectStorageWrapperException( // 抛出对象存储包装器异常，包装原始异常信息
          String.format("Failed to get the object keys with prefix '%s'", prefix), e); // 格式化错误消息，包含失败的前缀信息，便于调试和日志记录
    }
  }

  @Override
  public void insert(String key, String object) throws ObjectStorageWrapperException { // 插入新的Blob对象，如果对象已存在则抛出预条件失败异常，实现幂等性保证
    try { // 开始异常捕获块，处理Blob存储操作可能抛出的异常
      BlobClient blobClient = client.getBlobClient(key); // 根据key获取对应的Blob客户端对象，用于操作特定的Blob
      BlobParallelUploadOptions options = // 创建并行上传选项对象，配置上传操作的各项参数
          new BlobParallelUploadOptions(BinaryData.fromString(object)) // 将字符串对象转换为二进制数据并包装到上传选项中
              .setRequestConditions(new BlobRequestConditions().setIfNoneMatch("*")) // 设置请求条件，要求Blob不存在（ETag不匹配任何值），实现原子性插入
              .setParallelTransferOptions(parallelTransferOptions); // 设置并行传输选项，使用配置的并行参数优化上传性能
      blobClient.uploadWithResponse(options, requestTimeoutInSeconds, null); // 执行上传操作，使用配置的超时时间和选项参数
    } catch (BlobStorageException e) { // 捕获Blob存储特定异常，处理Blob操作失败的情况
      if (e.getErrorCode().equals(BlobErrorCode.BLOB_ALREADY_EXISTS)) { // 检查错误码是否为Blob已存在，如果是则抛出预条件失败异常
        throw new PreconditionFailedException( // 抛出预条件失败异常，表示插入操作违反了预条件（对象已存在）
            String.format( // 格式化错误消息，说明插入失败的原因
                "Failed to insert the object with key '%s' due to precondition failure", key), // 包含失败的key信息和预条件失败说明
            e); // 包装原始异常，便于问题追踪和调试
      }
      throw new ObjectStorageWrapperException( // 抛出对象存储包装器异常，包装原始异常信息
          String.format("Failed to insert the object with key '%s'", key), e); // 格式化错误消息，包含失败的key信息，便于调试和日志记录
    } catch (Exception e) { // 捕获其他通用异常，处理非Blob存储特定的错误情况
      throw new ObjectStorageWrapperException( // 抛出对象存储包装器异常，包装原始异常信息
          String.format("Failed to insert the object with key '%s'", key), e); // 格式化错误消息，包含失败的key信息，便于调试和日志记录
    }
  }

  @Override
  public void update(String key, String object, String version) // 更新指定的Blob对象，要求版本匹配才能成功更新，实现乐观并发控制
      throws ObjectStorageWrapperException { // 声明可能抛出对象存储包装器异常，表示更新操作可能失败
    try { // 开始异常捕获块，处理Blob存储操作可能抛出的异常
      BlobClient blobClient = client.getBlobClient(key); // 根据key获取对应的Blob客户端对象，用于操作特定的Blob
      BlobParallelUploadOptions options = // 创建并行上传选项对象，配置上传操作的各项参数
          new BlobParallelUploadOptions(BinaryData.fromString(object)) // 将字符串对象转换为二进制数据并包装到上传选项中
              .setRequestConditions(new BlobRequestConditions().setIfMatch(version)) // 设置请求条件，要求Blob的ETag与指定的版本匹配，实现乐观锁
              .setParallelTransferOptions(parallelTransferOptions); // 设置并行传输选项，使用配置的并行参数优化上传性能
      blobClient.uploadWithResponse(options, requestTimeoutInSeconds, null); // 执行上传操作，使用配置的超时时间和选项参数
    } catch (BlobStorageException e) { // 捕获Blob存储特定异常，处理Blob操作失败的情况
      if (e.getErrorCode().equals(BlobErrorCode.CONDITION_NOT_MET) // 检查错误码是否为条件不满足（版本不匹配）
          || e.getErrorCode().equals(BlobErrorCode.BLOB_NOT_FOUND)) { // 或Blob不存在，这两种情况都表示预条件失败
        throw new PreconditionFailedException( // 抛出预条件失败异常，表示更新操作违反了预条件（版本不匹配或对象不存在）
            String.format( // 格式化错误消息，说明更新失败的原因
                "Failed to update the object with key '%s' due to precondition failure", key), // 包含失败的key信息和预条件失败说明
            e); // 包装原始异常，便于问题追踪和调试
      }
      throw new ObjectStorageWrapperException( // 抛出对象存储包装器异常，包装原始异常信息
          String.format("Failed to update the object with key '%s'", key), e); // 格式化错误消息，包含失败的key信息，便于调试和日志记录
    } catch (Exception e) { // 捕获其他通用异常，处理非Blob存储特定的错误情况
      throw new ObjectStorageWrapperException( // 抛出对象存储包装器异常，包装原始异常信息
          String.format("Failed to update the object with key '%s'", key), e); // 格式化错误消息，包含失败的key信息，便于调试和日志记录
    }
  }

  @Override
  public void delete(String key) throws ObjectStorageWrapperException { // 删除指定的Blob对象，如果对象不存在则抛出预条件失败异常
    try { // 开始异常捕获块，处理Blob存储操作可能抛出的异常
      BlobClient blobClient = client.getBlobClient(key); // 根据key获取对应的Blob客户端对象，用于操作特定的Blob
      blobClient.delete(); // 执行删除操作，删除指定的Blob对象
    } catch (BlobStorageException e) { // 捕获Blob存储特定异常，处理Blob操作失败的情况
      if (e.getErrorCode().equals(BlobErrorCode.BLOB_NOT_FOUND)) { // 检查错误码是否为Blob不存在，如果是则抛出预条件失败异常
        throw new PreconditionFailedException( // 抛出预条件失败异常，表示删除操作违反了预条件（对象不存在）
            String.format( // 格式化错误消息，说明删除失败的原因
                "Failed to delete the object with key '%s' due to precondition failure", key), // 包含失败的key信息和预条件失败说明
            e); // 包装原始异常，便于问题追踪和调试
      }
      throw new ObjectStorageWrapperException( // 抛出对象存储包装器异常，包装原始异常信息
          String.format("Failed to delete the object with key '%s'", key), e); // 格式化错误消息，包含失败的key信息，便于调试和日志记录
    } catch (Exception e) { // 捕获其他通用异常，处理非Blob存储特定的错误情况
      throw new ObjectStorageWrapperException( // 抛出对象存储包装器异常，包装原始异常信息
          String.format("Failed to delete the object with key '%s'", key), e); // 格式化错误消息，包含失败的key信息，便于调试和日志记录
    }
  }

  @Override
  public void delete(String key, String version) throws ObjectStorageWrapperException { // 根据指定的key和版本删除Blob对象，要求版本匹配才能成功删除，实现乐观并发控制
    try { // 开始异常捕获块，处理Blob存储操作可能抛出的异常
      BlobClient blobClient = client.getBlobClient(key); // 根据key获取对应的Blob客户端对象，用于操作特定的Blob
      blobClient.deleteWithResponse( // 执行带响应的删除操作，可以设置条件和超时
          null, new BlobRequestConditions().setIfMatch(version), requestTimeoutInSeconds, null); // 设置删除条件，要求Blob的ETag与指定的版本匹配，实现乐观锁
    } catch (BlobStorageException e) { // 捕获Blob存储特定异常，处理Blob操作失败的情况
      if (e.getErrorCode().equals(BlobErrorCode.CONDITION_NOT_MET) // 检查错误码是否为条件不满足（版本不匹配）
          || e.getErrorCode().equals(BlobErrorCode.BLOB_NOT_FOUND)) { // 或Blob不存在，这两种情况都表示预条件失败
        throw new PreconditionFailedException( // 抛出预条件失败异常，表示删除操作违反了预条件（版本不匹配或对象不存在）
            String.format( // 格式化错误消息，说明删除失败的原因
                "Failed to delete the object with key '%s' due to precondition failure", key), // 包含失败的key信息和预条件失败说明
            e); // 包装原始异常，便于问题追踪和调试
      }
      throw new ObjectStorageWrapperException( // 抛出对象存储包装器异常，包装原始异常信息
          String.format("Failed to delete the object with key '%s'", key), e); // 格式化错误消息，包含失败的key信息，便于调试和日志记录
    } catch (Exception e) { // 捕获其他通用异常，处理非Blob存储特定的错误情况
      throw new ObjectStorageWrapperException( // 抛出对象存储包装器异常，包装原始异常信息
          String.format("Failed to delete the object with key '%s'", key), e); // 格式化错误消息，包含失败的key信息，便于调试和日志记录
    }
  }

  @Override
  public void deleteByPrefix(String prefix) throws ObjectStorageWrapperException { // 根据指定的前缀批量删除所有匹配的Blob对象，用于清理特定前缀下的所有数据
    try { // 开始异常捕获块，处理Blob存储操作可能抛出的异常
      client // 使用容器客户端执行批量删除操作
          .listBlobs(new ListBlobsOptions().setPrefix(prefix), requestTimeoutInSeconds) // 列出指定前缀下的所有Blob，使用配置的超时时间
          .forEach( // 遍历每个Blob项，执行删除操作
              blobItem -> { // 对每个Blob项执行lambda表达式
                try { // 开始内部异常捕获块，处理单个Blob删除可能抛出的异常
                  client.getBlobClient(blobItem.getName()).delete(); // 获取Blob客户端并删除该Blob对象
                } catch (BlobStorageException e) { // 捕获Blob存储特定异常，处理单个Blob删除失败的情况
                  if (!e.getErrorCode().equals(BlobErrorCode.BLOB_NOT_FOUND)) { // 检查错误码是否为Blob不存在，如果不是则重新抛出异常
                    throw e; // 重新抛出异常，中断批量删除操作
                  }
                }
              });
    } catch (Exception e) { // 捕获通用异常，处理批量删除操作失败的情况
      throw new ObjectStorageWrapperException( // 抛出对象存储包装器异常，包装原始异常信息
          String.format("Failed to delete the objects with prefix '%s'", prefix), e); // 格式化错误消息，包含失败的前缀信息，便于调试和日志记录
    }
  }

  @Override
  public void close() { // 关闭方法，用于释放资源
    // BlobContainerClient does not have a close method // BlobContainerClient没有close方法，因此该方法为空实现，Azure SDK会自动管理连接资源
  }
}