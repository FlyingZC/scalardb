package com.scalar.db.common;

import com.google.common.collect.ImmutableSet;
import com.scalar.db.api.Result;
import com.scalar.db.io.Column;
import com.scalar.db.io.Key;
import java.nio.ByteBuffer;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import javax.annotation.concurrent.Immutable;

/** An implementation of {@code Result} that only includes projected columns. */ // 这是一个仅包含投影列的Result实现类，用于在查询结果中只返回指定的列，减少数据传输开销
@Immutable // 使用不可变注解，确保该类实例在创建后不会被修改，符合函数式编程和线程安全的设计原则
public class ProjectedResult extends AbstractResult { // 投影结果类，继承自AbstractResult，通过包装原始Result对象并过滤列来实现列投影功能

  private final Result original; // 原始的Result对象，包含完整的查询结果数据，所有实际的数据读取操作都委托给该对象
  private final ImmutableSet<String> containedColumnNames; // 包含的列名集合，使用不可变集合存储当前投影结果中实际包含的所有列名，用于快速判断列是否存在

  public ProjectedResult(Result original, List<String> projections) { // 构造函数，接收原始Result对象和投影列列表，创建一个只包含指定列的投影结果
    this.original = Objects.requireNonNull(original); // 保存原始Result对象，使用Objects.requireNonNull确保original不为null，否则抛出NullPointerException

    ImmutableSet.Builder<String> builder = ImmutableSet.builder(); // 创建不可变集合的构建器，用于构建包含的列名集合
    original.getContainedColumnNames().stream() // 获取原始Result中所有列名并转换为流，准备进行过滤操作
        .filter(c -> projections.isEmpty() || projections.contains(c)) // 过滤列名：如果投影列表为空则保留所有列，否则只保留在投影列表中的列
        .forEach(builder::add); // 将过滤后的列名添加到构建器中，构建最终的包含列名集合
    containedColumnNames = builder.build(); // 构建不可变的列名集合并保存，确保后续操作中该集合不会被修改
  }

  /** @deprecated As of release 3.8.0. Will be removed in release 5.0.0 */ // 已废弃：从3.8.0版本开始废弃，计划在5.0.0版本移除，建议使用新的API
  @Deprecated // 标记该方法为已废弃，编译器会发出警告，提示开发者该方法在未来版本中将被移除
  @Override // 重写父类方法，提供分区键的获取功能
  public Optional<Key> getPartitionKey() { // 获取分区键，返回Optional包装的Key对象，可能为空
    Optional<Key> partitionKey = original.getPartitionKey(); // 从原始Result中获取分区键，委托给原始对象执行实际的数据读取
    checkKey(partitionKey); // 检查分区键中的所有列是否都在投影列集合中，如果不在则抛出异常
    return partitionKey; // 返回经过验证的分区键，确保只包含投影列中的列
  }

  /** @deprecated As of release 3.8.0. Will be removed in release 5.0.0 */ // 已废弃：从3.8.0版本开始废弃，计划在5.0.0版本移除，建议使用新的API
  @Deprecated // 标记该方法为已废弃，编译器会发出警告，提示开发者该方法在未来版本中将被移除
  @Override // 重写父类方法，提供聚类键的获取功能
  public Optional<Key> getClusteringKey() { // 获取聚类键，返回Optional包装的Key对象，可能为空
    Optional<Key> clusteringKey = original.getClusteringKey(); // 从原始Result中获取聚类键，委托给原始对象执行实际的数据读取
    checkKey(clusteringKey); // 检查聚类键中的所有列是否都在投影列集合中，如果不在则抛出异常
    return clusteringKey; // 返回经过验证的聚类键，确保只包含投影列中的列
  }

  private void checkKey(Optional<Key> key) { // 私有方法，检查键（分区键或聚类键）中的所有列是否都被包含在投影列集合中
    if (!key.isPresent()) { // 如果键不存在（Optional为空），则直接返回，无需进行检查
      return; // 键不存在，直接返回
    }
    for (Column<?> column : key.get().getColumns()) { // 遍历键中的所有列，检查每一列是否都在投影列集合中
      if (!containedColumnNames.contains(column.getName())) { // 如果列名不在投影列集合中，说明该列未被投影，抛出异常
        throw new IllegalStateException(CoreError.COLUMN_NOT_FOUND.buildMessage(column.getName())); // 抛出非法状态异常，提示列未找到，使用CoreError构建错误消息
      }
    }
  }

  @Override // 重写父类方法，提供判断指定列是否为null的功能
  public boolean isNull(String columnName) { // 判断指定列的值是否为null
    checkIfExists(columnName); // 检查指定列是否存在于投影列集合中，如果不存在则抛出异常
    return original.isNull(columnName); // 委托给原始Result对象执行实际的null判断操作
  }

  @Override // 重写父类方法，提供获取布尔类型列值的功能
  public boolean getBoolean(String columnName) { // 获取指定列的布尔值
    checkIfExists(columnName); // 检查指定列是否存在于投影列集合中，如果不存在则抛出异常
    return original.getBoolean(columnName); // 委托给原始Result对象执行实际的布尔值读取操作
  }

  @Override // 重写父类方法，提供获取整数类型列值的功能
  public int getInt(String columnName) { // 获取指定列的整数值
    checkIfExists(columnName); // 检查指定列是否存在于投影列集合中，如果不存在则抛出异常
    return original.getInt(columnName); // 委托给原始Result对象执行实际的整数值读取操作
  }

  @Override // 重写父类方法，提供获取长整型类型列值的功能
  public long getBigInt(String columnName) { // 获取指定列的长整型值
    checkIfExists(columnName); // 检查指定列是否存在于投影列集合中，如果不存在则抛出异常
    return original.getBigInt(columnName); // 委托给原始Result对象执行实际的长整型值读取操作
  }

  @Override // 重写父类方法，提供获取浮点类型列值的功能
  public float getFloat(String columnName) { // 获取指定列的浮点数值
    checkIfExists(columnName); // 检查指定列是否存在于投影列集合中，如果不存在则抛出异常
    return original.getFloat(columnName); // 委托给原始Result对象执行实际的浮点数值读取操作
  }

  @Override // 重写父类方法，提供获取双精度浮点类型列值的功能
  public double getDouble(String columnName) { // 获取指定列的双精度浮点数值
    checkIfExists(columnName); // 检查指定列是否存在于投影列集合中，如果不存在则抛出异常
    return original.getDouble(columnName); // 委托给原始Result对象执行实际的双精度浮点数值读取操作
  }

  @Nullable // 标记方法可能返回null值，告诉调用者需要对返回值进行null检查
  @Override // 重写父类方法，提供获取文本类型列值的功能
  public String getText(String columnName) { // 获取指定列的文本值，可能为null
    checkIfExists(columnName); // 检查指定列是否存在于投影列集合中，如果不存在则抛出异常
    return original.getText(columnName); // 委托给原始Result对象执行实际的文本值读取操作
  }

  @Nullable // 标记方法可能返回null值，告诉调用者需要对返回值进行null检查
  @Override // 重写父类方法，提供获取二进制大对象类型列值的功能
  public ByteBuffer getBlobAsByteBuffer(String columnName) { // 获取指定列的二进制大对象值，以ByteBuffer形式返回，可能为null
    checkIfExists(columnName); // 检查指定列是否存在于投影列集合中，如果不存在则抛出异常
    return original.getBlobAsByteBuffer(columnName); // 委托给原始Result对象执行实际的二进制大对象读取操作
  }

  @Nullable // 标记方法可能返回null值，告诉调用者需要对返回值进行null检查
  @Override // 重写父类方法，提供获取二进制大对象类型列值的功能
  public byte[] getBlobAsBytes(String columnName) { // 获取指定列的二进制大对象值，以字节数组形式返回，可能为null
    checkIfExists(columnName); // 检查指定列是否存在于投影列集合中，如果不存在则抛出异常
    return original.getBlobAsBytes(columnName); // 委托给原始Result对象执行实际的二进制大对象读取操作
  }

  @Nullable // 标记方法可能返回null值，告诉调用者需要对返回值进行null检查
  @Override // 重写父类方法，提供获取日期类型列值的功能
  public LocalDate getDate(String columnName) { // 获取指定列的日期值，可能为null
    checkIfExists(columnName); // 检查指定列是否存在于投影列集合中，如果不存在则抛出异常
    return original.getDate(columnName); // 委托给原始Result对象执行实际的日期值读取操作
  }

  @Nullable // 标记方法可能返回null值，告诉调用者需要对返回值进行null检查
  @Override // 重写父类方法，提供获取时间类型列值的功能
  public LocalTime getTime(String columnName) { // 获取指定列的时间值，可能为null
    checkIfExists(columnName); // 检查指定列是否存在于投影列集合中，如果不存在则抛出异常
    return original.getTime(columnName); // 委托给原始Result对象执行实际的时间值读取操作
  }

  @Nullable // 标记方法可能返回null值，告诉调用者需要对返回值进行null检查
  @Override // 重写父类方法，提供获取时间戳类型列值的功能
  public LocalDateTime getTimestamp(String columnName) { // 获取指定列的时间戳值，可能为null
    checkIfExists(columnName); // 检查指定列是否存在于投影列集合中，如果不存在则抛出异常
    return original.getTimestamp(columnName); // 委托给原始Result对象执行实际的时间戳值读取操作
  }

  @Nullable // 标记方法可能返回null值，告诉调用者需要对返回值进行null检查
  @Override // 重写父类方法，提供获取带时区时间戳类型列值的功能
  public Instant getTimestampTZ(String columnName) { // 获取指定列的带时区时间戳值，可能为null
    checkIfExists(columnName); // 检查指定列是否存在于投影列集合中，如果不存在则抛出异常
    return original.getTimestampTZ(columnName); // 委托给原始Result对象执行实际的带时区时间戳值读取操作
  }

  @Nullable // 标记方法可能返回null值，告诉调用者需要对返回值进行null检查
  @Override // 重写父类方法，提供获取通用对象类型列值的功能
  public Object getAsObject(String columnName) { // 获取指定列的值，以通用Object形式返回，可能为null
    checkIfExists(columnName); // 检查指定列是否存在于投影列集合中，如果不存在则抛出异常
    return original.getAsObject(columnName); // 委托给原始Result对象执行实际的通用对象读取操作
  }

  @Override // 重写父类方法，提供判断指定列是否存在的功能
  public boolean contains(String columnName) { // 判断指定列是否存在于投影结果中
    return containedColumnNames.contains(columnName); // 检查列名是否在包含列名集合中，返回判断结果
  }

  @Override // 重写父类方法，提供获取所有包含列名集合的功能
  public Set<String> getContainedColumnNames() { // 获取投影结果中包含的所有列名集合
    return containedColumnNames; // 返回包含的列名集合，该集合在构造时已构建完成且不可变
  }

  @Override // 重写父类方法，提供获取所有列数据的功能
  public Map<String, Column<?>> getColumns() { // 获取投影结果中的所有列，以Map形式返回，键为列名，值为Column对象
    return original.getColumns().entrySet().stream() // 从原始Result中获取所有列并转换为流，准备进行过滤操作
        .filter(e -> containedColumnNames.contains(e.getKey())) // 过滤列：只保留列名在投影列集合中的列
        .collect(Collectors.toMap(Entry::getKey, Entry::getValue)); // 将过滤后的列收集为Map，键为列名，值为Column对象
  }
}
