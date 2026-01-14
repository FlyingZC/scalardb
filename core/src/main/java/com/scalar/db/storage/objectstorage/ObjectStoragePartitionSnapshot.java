package com.scalar.db.storage.objectstorage;

import com.scalar.db.api.Delete;
import com.scalar.db.api.Put;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.exception.storage.NoMutationException;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Optional;
import javax.annotation.Nullable;

@SuppressFBWarnings({"EI_EXPOSE_REP", "EI_EXPOSE_REP2"})
public class ObjectStoragePartitionSnapshot { // 对象存储分区快照类，用于表示某个特定分区在某个时间点的状态快照，支持从序列化数据或已存在的分区对象创建快照
  private final String namespaceName; // 命名空间名称，用于标识数据库的逻辑命名空间
  private final String tableName; // 表名称，用于标识具体的表
  private final String partitionKey; // 分区键，用于标识分区的唯一键值
  private final ObjectStoragePartition partition; // 对象存储分区对象，包含该分区的所有数据副本
  private final String readVersion; // 读取版本号，用于标识快照的版本，可为null表示未指定版本

  public ObjectStoragePartitionSnapshot( // 构造函数：从对象键、序列化分区数据和读取版本创建分区快照
      String objectKey, String serializedPartition, @Nullable String readVersion) { // 对象键用于解析命名空间、表名和分区键；序列化分区数据将被反序列化为分区对象；读取版本可为null
    String[] parts = ObjectStorageUtils.parseObjectKey(objectKey); // 解析对象键，提取出命名空间、表名和分区键三个部分
    String namespaceName = parts[0]; // 从解析结果中获取命名空间名称
    String tableName = parts[1]; // 从解析结果中获取表名称
    String partitionKey = parts[2]; // 从解析结果中获取分区键
    this.namespaceName = namespaceName; // 将命名空间名称赋值给成员变量
    this.tableName = tableName; // 将表名称赋值给成员变量
    this.partitionKey = partitionKey; // 将分区键赋值给成员变量
    this.partition = ObjectStoragePartition.deserialize(serializedPartition); // 将序列化的分区数据反序列化为分区对象并赋值给成员变量
    this.readVersion = readVersion; // 将读取版本号赋值给成员变量
  }

  public ObjectStoragePartitionSnapshot( // 构造函数：从对象键、已存在的分区对象和读取版本创建分区快照
      String objectKey, ObjectStoragePartition partition, @Nullable String readVersion) { // 对象键用于解析命名空间、表名和分区键；分区对象直接使用；读取版本可为null
    String[] parts = ObjectStorageUtils.parseObjectKey(objectKey); // 解析对象键，提取出命名空间、表名和分区键三个部分
    String namespaceName = parts[0]; // 从解析结果中获取命名空间名称
    String tableName = parts[1]; // 从解析结果中获取表名称
    String partitionKey = parts[2]; // 从解析结果中获取分区键
    this.namespaceName = namespaceName; // 将命名空间名称赋值给成员变量
    this.tableName = tableName; // 将表名称赋值给成员变量
    this.partitionKey = partitionKey; // 将分区键赋值给成员变量
    this.partition = partition; // 将传入的分区对象直接赋值给成员变量
    this.readVersion = readVersion; // 将读取版本号赋值给成员变量
  }

  public String getNamespaceName() { // 获取命名空间名称的方法
    return namespaceName; // 返回成员变量namespaceName的值
  }

  public String getTableName() { // 获取表名称的方法
    return tableName; // 返回成员变量tableName的值
  }

  public String getPartitionKey() { // 获取分区键的方法
    return partitionKey; // 返回成员变量partitionKey的值
  }

  public ObjectStoragePartition getPartition() { // 获取分区对象的方法
    return partition; // 返回成员变量partition的值
  }

  public Optional<String> getReadVersion() { // 获取读取版本号的方法，使用Optional包装以支持null值
    return Optional.ofNullable(readVersion); // 将readVersion包装为Optional对象返回，如果readVersion为null则返回空Optional
  }

  public String getObjectKey() { // 获取对象键的方法，用于构建完整的对象存储键
    return ObjectStorageUtils.getObjectKey(namespaceName, tableName, partitionKey); // 使用ObjectStorageUtils工具类根据命名空间、表名和分区键构建对象键
  }

  public void applyPut(Put put, TableMetadata tableMetadata) throws NoMutationException { // 应用Put操作到分区快照，将插入或更新操作应用到分区数据中
    partition.applyPut(put, tableMetadata); // 委托给底层的partition对象执行Put操作，传入put操作对象和表元数据
  }

  public void applyDelete(Delete delete, TableMetadata tableMetadata) throws NoMutationException { // 应用Delete操作到分区快照，将删除操作应用到分区数据中
    partition.applyDelete(delete, tableMetadata); // 委托给底层的partition对象执行Delete操作，传入delete操作对象和表元数据
  }
}
