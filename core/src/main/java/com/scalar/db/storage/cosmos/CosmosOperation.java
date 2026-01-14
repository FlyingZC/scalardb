package com.scalar.db.storage.cosmos;

import com.azure.cosmos.models.PartitionKey;
import com.google.common.base.Joiner;
import com.google.common.collect.Streams;
import com.scalar.db.api.Operation;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.Column;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.Immutable;

/** A class to treating utilities for an operation */ // 这是一个用于处理操作的工具类
@Immutable // 使用@Immutable注解标记该类为不可变类，确保线程安全
public class CosmosOperation { // Cosmos操作工具类，用于包装和操作Cosmos DB中的操作对象，提供分区键、ID等关键信息的生成和验证功能
  private final Operation operation; // 封装的ScalarDB操作对象，包含Get、Put、Delete、Scan等具体操作信息
  private final TableMetadata metadata; // 表元数据，包含表的结构信息如分区键、聚类键等定义

  public CosmosOperation(Operation operation, TableMetadata metadata) { // 构造函数，初始化Cosmos操作对象
    this.operation = operation; // 将传入的操作对象赋值给成员变量
    this.metadata = metadata; // 将传入的表元数据赋值给成员变量
  }

  public boolean isPrimaryKeySpecified() { // 检查操作是否指定了完整的主键（包括分区键和聚类键）
    if (metadata.getClusteringKeyNames().isEmpty()) { // 如果表的聚类键为空，说明只有分区键
      return true; // 直接返回true，因为分区键在操作中必然存在
    }

    if (operation.getClusteringKey().isPresent()) { // 如果操作中包含聚类键
      Set<String> set = // 创建一个集合来存储操作中指定的聚类键列名
          operation.getClusteringKey().get().getColumns().stream() // 获取聚类键的所有列并转换为流
              .map(Column::getName) // 提取每列的名称
              .collect(Collectors.toSet()); // 将列名收集到Set集合中
      return set.containsAll(metadata.getClusteringKeyNames()); // 检查操作中的聚类键是否包含表定义的所有聚类键
    } else { // 如果操作中没有包含聚类键
      return false; // 返回false，表示主键不完整
    }
  }

  @Nonnull // 标注返回值不为空
  public Operation getOperation() { // 获取封装的ScalarDB操作对象
    return operation; // 返回操作对象
  }

  @Nonnull // 标注返回值不为空
  public String getConcatenatedPartitionKey() { // 获取拼接后的分区键字符串，用于Cosmos DB的分区路由
    Map<String, Column<?>> keyMap = new HashMap<>(); // 创建映射表，用于按列名快速查找列对象
    operation.getPartitionKey().getColumns().forEach(c -> keyMap.put(c.getName(), c)); // 将操作中的分区键列按名称存入映射表

    ConcatenationVisitor visitor = new ConcatenationVisitor(); // 创建拼接访问器，用于将分区键列的值拼接成字符串
    metadata.getPartitionKeyNames().forEach(name -> keyMap.get(name).accept(visitor)); // 按表元数据中定义的分区键顺序，依次接受访问器处理

    return visitor.build(); // 返回拼接完成的分区键字符串
  }

  @Nonnull // 标注返回值不为空
  public PartitionKey getCosmosPartitionKey() { // 获取Cosmos DB的PartitionKey对象
    return new PartitionKey(getConcatenatedPartitionKey()); // 使用拼接后的分区键字符串创建Cosmos DB的PartitionKey对象
  }

  @Nonnull // 标注返回值不为空
  public String getId() { // 获取Cosmos DB文档的唯一ID，由分区键和聚类键拼接而成
    Map<String, Column<?>> keyMap = new HashMap<>(); // 创建映射表，用于按列名快速查找列对象
    operation.getPartitionKey().getColumns().forEach(c -> keyMap.put(c.getName(), c)); // 将操作中的分区键列按名称存入映射表
    operation // 获取操作对象
        .getClusteringKey() // 尝试获取聚类键
        .ifPresent(k -> k.getColumns().forEach(c -> keyMap.put(c.getName(), c))); // 如果存在聚类键，将其列按名称存入映射表

    ConcatenationVisitor visitor = new ConcatenationVisitor(); // 创建拼接访问器，用于将主键列的值拼接成字符串
    Streams.concat( // 将分区键名和聚类键名的流合并为一个流
            metadata.getPartitionKeyNames().stream(), metadata.getClusteringKeyNames().stream())
        .forEach(name -> keyMap.get(name).accept(visitor)); // 按表元数据中定义的主键顺序，依次接受访问器处理

    return visitor.build(); // 返回拼接完成的ID字符串
  }

  @SafeVarargs // 标注支持可变参数，抑制编译器关于类型安全的警告
  public final void checkArgument(Class<? extends Operation>... expected) { // 检查操作类型是否符合预期，如果不符合则抛出异常
    for (Class<? extends Operation> e : expected) { // 遍历所有预期的操作类型
      if (e.isInstance(operation)) { // 检查当前操作是否是预期类型的实例
        return; // 如果匹配，直接返回，验证通过
      }
    }
    throw new IllegalArgumentException( // 如果所有预期类型都不匹配，抛出非法参数异常
        Joiner.on(" ") // 使用空格连接各个字符串片段
            .join(
                new String[] {
                  operation.getClass().toString(), "is passed where something like", // 实际传入的操作类型
                  expected[0].toString(), "is expected" // 期望的操作类型
                }));
  }
}
