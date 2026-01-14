package com.scalar.db.storage.objectstorage;

import com.scalar.db.api.Delete;
import com.scalar.db.api.Mutation;
import com.scalar.db.api.Put;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.common.CoreError;
import com.scalar.db.common.TableMetadataManager;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.exception.storage.RetriableExecutionException;
import java.util.Collections;
import java.util.List;
import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe
public class MutateStatementHandler extends StatementHandler { // 变更语句处理器，负责处理对象存储中的Put和Delete操作，继承自StatementHandler基类，使用乐观并发控制确保数据一致性
  public MutateStatementHandler( // 构造函数，初始化对象存储包装器和元数据管理器
      ObjectStorageWrapper wrapper, TableMetadataManager metadataManager) { // wrapper：对象存储包装器，用于与底层对象存储交互；metadataManager：表元数据管理器，用于获取表结构信息
    super(wrapper, metadataManager); // 调用父类StatementHandler的构造函数，初始化wrapper和metadataManager
  }

  public void handle(Mutation mutation) throws ExecutionException { // 处理单个变更操作（Put或Delete），将变更应用到对象存储中
    TableMetadata tableMetadata = metadataManager.getTableMetadata(mutation); // 根据mutation获取对应的表元数据，包含列定义、分区键、聚类键等信息
    ObjectStorageMutation objectStorageMutation = // 创建对象存储变更对象，将mutation转换为对象存储格式
        new ObjectStorageMutation(mutation, tableMetadata); // 使用mutation和表元数据构造ObjectStorageMutation，用于后续的分区键拼接
    String objectKey = // 生成对象存储的对象键，用于唯一标识分区对象
        ObjectStoragePartition.getObjectKey( // 调用ObjectStoragePartition的静态方法生成对象键
            getNamespace(mutation), // 获取mutation的命名空间
            getTable(mutation), // 获取mutation的表名
            objectStorageMutation.getConcatenatedPartitionKey()); // 获取拼接后的分区键字符串
    mutate(objectKey, Collections.singletonList(mutation)); // 调用mutate方法执行实际的变更操作，将单个mutation包装成列表
  }

  public void handle(List<? extends Mutation> mutations) throws ExecutionException { // 处理批量变更操作，所有mutation必须属于同一分区
    // mutations assumed to be for the same partition // 假设所有mutation都针对同一个分区
    TableMetadata tableMetadata = metadataManager.getTableMetadata(mutations.get(0)); // 获取第一个mutation对应的表元数据
    ObjectStorageMutation objectStorageMutation = // 创建对象存储变更对象
        new ObjectStorageMutation(mutations.get(0), tableMetadata); // 使用第一个mutation和表元数据构造
    String partitionKey = objectStorageMutation.getConcatenatedPartitionKey(); // 获取拼接后的分区键字符串
    String objectKey = // 生成对象存储的对象键
        ObjectStoragePartition.getObjectKey( // 调用静态方法生成对象键
            getNamespace(mutations.get(0)), getTable(mutations.get(0)), partitionKey); // 使用第一个mutation的命名空间、表名和分区键
    mutate(objectKey, mutations); // 调用mutate方法执行批量变更操作
  }

  private void mutate(String objectKey, List<? extends Mutation> mutations) // 执行变更操作的核心方法，读取分区快照、应用所有mutation、写回对象存储
      throws ExecutionException { // 可能抛出执行异常
    ObjectStoragePartitionSnapshot snapshot = getPartition(objectKey); // 从对象存储获取分区快照，包含分区数据和版本信息
    for (Mutation mutation : mutations) { // 遍历所有mutation，依次应用到快照上
      TableMetadata tableMetadata = metadataManager.getTableMetadata(mutation); // 获取当前mutation对应的表元数据
      if (mutation instanceof Put) { // 如果mutation是Put操作
        snapshot.applyPut((Put) mutation, tableMetadata); // 在快照上应用Put操作，插入或更新记录
      } else { // 如果mutation不是Put操作
        assert mutation instanceof Delete; // 断言mutation是Delete操作
        snapshot.applyDelete((Delete) mutation, tableMetadata); // 在快照上应用Delete操作，删除记录
      }
    }
    writePartition(snapshot); // 将应用所有mutation后的快照写回对象存储
  }

  /**
   * Writes a partition to the object storage.
   *
   * @param snapshot the partition snapshot
   * @throws ExecutionException if a failure occurs during the operation
   */
  private void writePartition(ObjectStoragePartitionSnapshot snapshot) throws ExecutionException { // 将分区快照写入对象存储，根据是否有版本信息选择insert或update操作
    try { // 捕获可能发生的异常
      if (snapshot.getReadVersion().isPresent()) { // 如果快照包含读取版本信息，说明分区已存在
        if (!snapshot.getPartition().isEmpty()) { // 如果分区不为空
          wrapper.update( // 执行更新操作，使用乐观并发控制
              snapshot.getObjectKey(), // 对象键
              snapshot.getPartition().serialize(), // 序列化后的分区数据
              snapshot.getReadVersion().get()); // 读取版本号，用于乐观并发检查
        } else { // 如果分区为空
          wrapper.delete(snapshot.getObjectKey(), snapshot.getReadVersion().get()); // 删除对象，使用版本号确保删除正确的版本
        }
      } else { // 如果快照不包含读取版本信息，说明分区不存在
        if (!snapshot.getPartition().isEmpty()) { // 如果分区不为空
          wrapper.insert(snapshot.getObjectKey(), snapshot.getPartition().serialize()); // 执行插入操作，创建新对象
        }
      }
    } catch (PreconditionFailedException | ConflictOccurredException e) { // 捕获并发冲突异常
      throw new RetriableExecutionException( // 抛出可重试执行异常
          CoreError.OBJECT_STORAGE_CONFLICT_OCCURRED_IN_MUTATION.buildMessage(e.getMessage()), e); // 构建错误消息，包含原始异常信息
    } catch (ObjectStorageWrapperException e) { // 捕获对象存储包装器异常
      throw new ExecutionException( // 抛出执行异常
          CoreError.OBJECT_STORAGE_ERROR_OCCURRED_IN_MUTATION.buildMessage(e.getMessage()), e); // 构建错误消息，包含原始异常信息
    }
  }

  /**
   * Gets a partition and its version as a snapshot from the object storage.
   *
   * @param objectKey the object key
   * @return the partition
   * @throws ExecutionException if a failure occurs during the operation
   */
  private ObjectStoragePartitionSnapshot getPartition(String objectKey) throws ExecutionException { // 从对象存储获取分区快照，包含分区数据和版本信息
    try { // 捕获可能发生的异常
      return wrapper // 调用wrapper的get方法获取对象
          .get(objectKey) // 根据对象键获取对象
          .map( // 如果对象存在，将响应转换为分区快照
              response -> // 响应对象
                  new ObjectStoragePartitionSnapshot( // 创建分区快照
                      objectKey, response.getPayload(), response.getVersion())) // 使用对象键、载荷和版本号构造
          .orElseGet( // 如果对象不存在，创建空的分区快照
              () -> // lambda表达式
                  new ObjectStoragePartitionSnapshot( // 创建空的分区快照
                      objectKey, new ObjectStoragePartition(null), null)); // 使用对象键、空分区和null版本号构造
    } catch (ObjectStorageWrapperException e) { // 捕获对象存储包装器异常
      throw new ExecutionException( // 抛出执行异常
          CoreError.OBJECT_STORAGE_ERROR_OCCURRED_IN_MUTATION.buildMessage(e.getMessage()), e); // 构建错误消息，包含原始异常信息
    }
  }
}
