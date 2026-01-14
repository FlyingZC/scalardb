package com.scalar.db.storage.objectstorage;

import com.scalar.db.common.CoreError;
import com.scalar.db.exception.storage.ExecutionException;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;

/**
 * Iterator that streams records from partitions in a lazy manner, loading partitions on-demand
 * instead of loading all records into memory at once.
 */
@SuppressFBWarnings("EI_EXPOSE_REP2")
public class StreamingRecordIterator implements Iterator<ObjectStorageRecord> { // 流式记录迭代器，用于从ObjectStorage分区中按需懒加载记录，避免一次性将所有记录加载到内存中，实现高效的流式遍历
  private final ObjectStorageWrapper wrapper; // ObjectStorage包装器，用于与底层对象存储服务交互，执行实际的分区数据获取操作
  private final String namespaceName; // 命名空间名称，用于标识数据所属的命名空间，是对象存储键的一部分
  private final String tableName; // 表名称，用于标识数据所属的表，是对象存储键的一部分
  private final Iterator<String> partitionKeyIterator; // 分区键迭代器，用于遍历所有需要加载的分区键，实现分区的逐个加载
  private Iterator<ObjectStorageRecord> partitionRecordIterator; // 当前分区的记录迭代器，用于遍历当前已加载分区中的所有记录

  public StreamingRecordIterator( // 构造函数，初始化流式记录迭代器，设置必要的上下文信息和分区键列表
      ObjectStorageWrapper wrapper, // ObjectStorage包装器参数，用于后续的分区数据获取
      String namespaceName, // 命名空间名称参数
      String tableName, // 表名称参数
      List<String> partitionKeys) { // 分区键列表参数，包含需要遍历的所有分区键
    this.wrapper = wrapper; // 保存ObjectStorage包装器引用
    this.namespaceName = namespaceName; // 保存命名空间名称
    this.tableName = tableName; // 保存表名称
    this.partitionKeyIterator = partitionKeys.iterator(); // 将分区键列表转换为迭代器，用于后续的遍历
    this.partitionRecordIterator = Collections.emptyIterator(); // 初始化当前分区记录迭代器为空迭代器，等待首次调用hasNext时加载第一个分区
  }

  @Override
  public boolean hasNext() { // 判断是否还有下一条记录，这是Iterator接口的核心方法，实现懒加载逻辑
    while (!partitionRecordIterator.hasNext() && partitionKeyIterator.hasNext()) { // 当当前分区的记录已遍历完且还有未加载的分区时，循环加载下一个分区
      loadNextPartition(); // 调用方法加载下一个分区的数据到内存
    }
    return partitionRecordIterator.hasNext(); // 返回当前分区记录迭代器是否还有下一条记录
  }

  @Override
  public ObjectStorageRecord next() { // 获取下一条记录，这是Iterator接口的核心方法
    if (!hasNext()) { // 检查是否还有记录，如果没有则抛出异常
      throw new java.util.NoSuchElementException(); // 抛出无元素异常，符合Iterator接口规范
    }
    return partitionRecordIterator.next(); // 返回当前分区记录迭代器的下一条记录
  }

  private void loadNextPartition() { // 加载下一个分区的私有方法，实现按需加载分区的核心逻辑
    try { // 捕获可能的执行异常
      String partitionKey = partitionKeyIterator.next(); // 获取下一个分区键
      ObjectStoragePartition partition = getPartition(partitionKey); // 根据分区键从对象存储中获取分区数据
      partitionRecordIterator = partition.getRecords().values().iterator(); // 将分区中的记录集合转换为迭代器，用于后续的记录遍历
    } catch (ExecutionException e) { // 捕获执行异常
      throw new RuntimeException( // 将执行异常包装为运行时异常抛出
          CoreError.OBJECT_STORAGE_ERROR_OCCURRED_IN_SELECTION.buildMessage(e.getMessage()), e); // 使用CoreError构建错误消息，提供更友好的错误信息
    }
  }

  private ObjectStoragePartition getPartition(String partitionKey) throws ExecutionException { // 根据分区键获取分区数据的私有方法，负责与对象存储服务的交互
    try { // 捕获可能的异常
      Optional<ObjectStorageWrapperResponse> response = // 调用wrapper获取分区数据，返回Optional包装的响应
          wrapper.get(ObjectStorageUtils.getObjectKey(namespaceName, tableName, partitionKey)); // 使用工具方法构建对象存储键，包含命名空间、表名和分区键
      if (!response.isPresent()) { // 检查响应是否存在，即分区数据是否存在
        return new ObjectStoragePartition(Collections.emptyMap()); // 如果分区不存在，返回一个空的分区对象
      }
      return ObjectStoragePartition.deserialize(response.get().getPayload()); // 如果分区存在，将响应的负载反序列化为ObjectStoragePartition对象
    } catch (ObjectStorageWrapperException e) { // 捕获对象存储包装器异常
      throw new ExecutionException( // 将包装器异常转换为执行异常抛出
          CoreError.OBJECT_STORAGE_ERROR_OCCURRED_IN_SELECTION.buildMessage(e.getMessage()), e); // 使用CoreError构建错误消息
    }
  }
}
