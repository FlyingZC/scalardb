package com.scalar.db.storage.objectstorage;

import com.scalar.db.api.Mutation;
import com.scalar.db.api.Put;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.Column;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.Immutable;

@Immutable
public class ObjectStorageMutation extends ObjectStorageOperation { // ObjectStorage存储的变更操作类，继承自ObjectStorageOperation，用于包装Mutation操作并转换为ObjectStorageRecord记录，在scalardb的对象存储实现中负责将Put操作转换为对象存储格式
  ObjectStorageMutation(Mutation mutation, TableMetadata metadata) { // 构造函数，接收Mutation操作对象和表元数据，调用父类构造函数进行初始化
    super(mutation, metadata); // 调用父类ObjectStorageOperation的构造函数，传入mutation和metadata参数
  }

  @Nonnull
  public ObjectStorageRecord makeRecord() { // 创建新的ObjectStorageRecord记录，用于插入操作，返回非空的记录对象
    Mutation mutation = (Mutation) getOperation(); // 获取当前操作对象并强制转换为Mutation类型

    assert mutation instanceof Put; // 断言当前操作必须是Put类型，确保只有Put操作才能创建新记录
    Put put = (Put) getOperation(); // 将操作对象转换为Put类型，用于后续处理

    return ObjectStorageRecord.newBuilder() // 使用Builder模式构建ObjectStorageRecord对象
        .id(getRecordId()) // 设置记录的唯一标识ID
        .partitionKey(toMap(put.getPartitionKey().getColumns())) // 将分区键列转换为Map格式
        .clusteringKey(
            put.getClusteringKey().map(k -> toMap(k.getColumns())).orElse(Collections.emptyMap())) // 将聚类键列转换为Map格式，如果不存在则返回空Map
        .values(toMapForPut(put)) // 将Put操作中的所有列值转换为Map格式
        .build(); // 构建并返回ObjectStorageRecord对象
  }

  @Nonnull
  public ObjectStorageRecord makeRecord(ObjectStorageRecord existingRecord) { // 基于已存在的记录创建更新后的ObjectStorageRecord，用于更新操作，返回非空的更新记录对象
    Mutation mutation = (Mutation) getOperation(); // 获取当前操作对象并强制转换为Mutation类型

    assert mutation instanceof Put; // 断言当前操作必须是Put类型，确保只有Put操作才能更新记录
    Put put = (Put) mutation; // 将操作对象转换为Put类型，用于后续处理

    Map<String, Object> newValues = new HashMap<>(existingRecord.getValues()); // 创建新的值Map，初始化为已存在记录的值，用于后续更新
    newValues.putAll(toMapForPut(put)); // 将Put操作中的所有列值合并到新值Map中，实现更新功能
    return ObjectStorageRecord.newBuilder() // 使用Builder模式构建更新后的ObjectStorageRecord对象
        .id(existingRecord.getId()) // 保持原有记录的ID不变
        .partitionKey(existingRecord.getPartitionKey()) // 保持原有记录的分区键不变
        .clusteringKey(existingRecord.getClusteringKey()) // 保持原有记录的聚类键不变
        .values(newValues) // 设置更新后的值Map
        .build(); // 构建并返回更新后的ObjectStorageRecord对象
  }

  private Map<String, Object> toMap(Collection<Column<?>> columns) { // 将列集合转换为Map格式的私有辅助方法，用于处理键列（分区键和聚类键）的转换
    MapVisitor visitor = new MapVisitor(); // 创建MapVisitor访问器对象，用于遍历列并转换为Map
    columns.forEach(c -> c.accept(visitor)); // 遍历所有列，让每个列接受访问器的访问，将列数据转换为Map条目
    return visitor.get(); // 返回访问器收集到的Map结果
  }

  private Map<String, Object> toMapForPut(Put put) { // 将Put操作中的所有列转换为Map格式的私有辅助方法，用于处理Put操作值的转换
    MapVisitor visitor = new MapVisitor(); // 创建MapVisitor访问器对象，用于遍历列并转换为Map
    put.getColumns().values().forEach(c -> c.accept(visitor)); // 遍历Put操作中的所有列值，让每个列接受访问器的访问
    return visitor.get(); // 返回访问器收集到的Map结果
  }
}
