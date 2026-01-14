package com.scalar.db.storage.objectstorage;

import com.scalar.db.api.Operation;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.Column;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.Immutable;

@Immutable
public class ObjectStorageOperation { // ObjectStorageOperation类是对象存储操作的包装类，用于将ScalarDB的标准操作转换为对象存储所需的格式，负责处理分区键和聚类键的拼接逻辑，是不可变线程安全的类
  private final Operation operation; // 原始的ScalarDB操作对象，包含操作类型、目标表、分区键、聚类键等信息，是核心操作数据的来源
  private final TableMetadata metadata; // 目标表的元数据信息，包含表结构、分区键列名、聚类键列名等定义，用于指导键的拼接顺序和格式

  public ObjectStorageOperation(Operation operation, TableMetadata metadata) { // 构造函数，接收原始操作对象和表元数据，初始化对象存储操作包装器
    this.operation = operation; // 将传入的原始操作对象赋值给成员变量，保存操作的所有原始信息
    this.metadata = metadata; // 将传入的表元数据赋值给成员变量，保存表的结构定义信息
  }

  @Nonnull
  public Operation getOperation() { // 获取原始的ScalarDB操作对象，用于后续的操作执行和参数提取
    return operation; // 返回成员变量中保存的原始操作对象
  }

  @Nonnull
  public String getConcatenatedPartitionKey() { // 获取拼接后的分区键字符串，将分区键的所有列按照元数据定义的顺序拼接成一个字符串，用于对象存储的主键生成
    Map<String, Column<?>> keyMap = new HashMap<>(); // 创建一个HashMap用于存储分区键的列名到列对象的映射，便于按列名快速查找
    operation.getPartitionKey().getColumns().forEach(c -> keyMap.put(c.getName(), c)); // 遍历操作对象中的分区键列，将每列的列名作为键，列对象作为值存入map中

    ConcatenationVisitor visitor = new ConcatenationVisitor(); // 创建一个拼接访问者对象，该访问者负责将列值按照特定格式拼接成字符串
    metadata.getPartitionKeyNames().forEach(name -> keyMap.get(name).accept(visitor)); // 按照元数据中定义的分区键列名顺序，从map中取出对应的列对象，并让访问者处理该列以拼接其值

    return visitor.build(); // 调用访问者的build方法，返回最终拼接完成的分区键字符串
  }

  @Nonnull
  public String getConcatenatedClusteringKey() { // 获取拼接后的聚类键字符串，将聚类键的所有列按照元数据定义的顺序拼接成一个字符串，用于对象存储的主键生成
    Map<String, Column<?>> keyMap = new HashMap<>(); // 创建一个HashMap用于存储聚类键的列名到列对象的映射，便于按列名快速查找
    operation
        .getClusteringKey()
        .ifPresent(k -> k.getColumns().forEach(c -> keyMap.put(c.getName(), c))); // 如果操作对象中存在聚类键，则遍历聚类键列，将每列的列名作为键，列对象作为值存入map中

    ConcatenationVisitor visitor = new ConcatenationVisitor(); // 创建一个拼接访问者对象，该访问者负责将列值按照特定格式拼接成字符串
    metadata.getClusteringKeyNames().forEach(name -> keyMap.get(name).accept(visitor)); // 按照元数据中定义的聚类键列名顺序，从map中取出对应的列对象，并让访问者处理该列以拼接其值

    return visitor.build(); // 调用访问者的build方法，返回最终拼接完成的聚类键字符串
  }

  @Nonnull
  public String getRecordId() { // 获取记录的唯一标识符，将分区键和聚类键拼接成完整的记录ID，用于在对象存储中唯一定位一条记录
    if (operation.getClusteringKey().isPresent()) { // 判断操作对象中是否存在聚类键，如果存在则需要拼接分区键和聚类键
      return String.join(
          String.valueOf(ObjectStorageUtils.CONCATENATED_KEY_DELIMITER), // 使用对象存储工具类中定义的连接符作为分隔符，将分区键和聚类键连接起来
          getConcatenatedPartitionKey(), // 获取拼接后的分区键字符串作为记录ID的第一部分
          getConcatenatedClusteringKey()); // 获取拼接后的聚类键字符串作为记录ID的第二部分
    }
    return getConcatenatedPartitionKey(); // 如果不存在聚类键，则直接返回拼接后的分区键作为记录ID
  }
}
