package com.scalar.db.api;

import static com.google.common.base.Preconditions.checkNotNull;

import com.google.common.collect.ImmutableMap;
import com.scalar.db.api.OperationBuilder.AbacReadTagAttribute;
import com.scalar.db.api.OperationBuilder.AbacWriteTagAttribute;
import com.scalar.db.api.OperationBuilder.Attribute;
import com.scalar.db.api.OperationBuilder.ClearAbacReadTagAttribute;
import com.scalar.db.api.OperationBuilder.ClearAbacWriteTagAttribute;
import com.scalar.db.api.OperationBuilder.ClearAttribute;
import com.scalar.db.api.OperationBuilder.ClearClusteringKey;
import com.scalar.db.api.OperationBuilder.ClearNamespace;
import com.scalar.db.api.OperationBuilder.ClearValues;
import com.scalar.db.api.OperationBuilder.ClusteringKey;
import com.scalar.db.api.OperationBuilder.PartitionKeyBuilder;
import com.scalar.db.api.OperationBuilder.TableBuilder;
import com.scalar.db.api.OperationBuilder.Values;
import com.scalar.db.io.BigIntColumn;
import com.scalar.db.io.BlobColumn;
import com.scalar.db.io.BooleanColumn;
import com.scalar.db.io.Column;
import com.scalar.db.io.DateColumn;
import com.scalar.db.io.DoubleColumn;
import com.scalar.db.io.FloatColumn;
import com.scalar.db.io.IntColumn;
import com.scalar.db.io.Key;
import com.scalar.db.io.TextColumn;
import com.scalar.db.io.TimeColumn;
import com.scalar.db.io.TimestampColumn;
import com.scalar.db.io.TimestampTZColumn;
import java.nio.ByteBuffer;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nullable;

public class UpsertBuilder { // Upsert操作构建器，用于构建Upsert（插入或更新）操作，采用流式API设计模式，支持链式调用

  public static class Namespace // 命名空间构建类，用于设置操作的命名空间，是构建链的起点
      implements OperationBuilder.Namespace<Table>, OperationBuilder.Table<PartitionKey> { // 实现命名空间和表接口，支持流式API

    Namespace() {} // 私有构造函数，防止外部直接实例化

    @Override
    public Table namespace(String namespaceName) { // 设置命名空间名称，返回Table构建器
      checkNotNull(namespaceName); // 校验命名空间名称不为空
      return new Table(namespaceName); // 创建并返回Table构建器实例
    }

    @Override
    public PartitionKey table(String tableName) { // 直接设置表名，跳过命名空间，返回PartitionKey构建器
      checkNotNull(tableName); // 校验表名不为空
      return new PartitionKey(null, tableName); // 创建PartitionKey构建器，命名空间为null
    }
  }

  public static class Table extends TableBuilder<PartitionKey> { // 表构建类，继承自TableBuilder，用于设置表名

    private Table(String namespaceName) { // 私有构造函数，接收命名空间名称
      super(namespaceName); // 调用父类构造函数，保存命名空间名称
    }

    @Override
    public PartitionKey table(String tableName) { // 设置表名，返回PartitionKey构建器
      checkNotNull(tableName); // 校验表名不为空
      return new PartitionKey(namespace, tableName); // 创建PartitionKey构建器，传入命名空间和表名
    }
  }

  public static class PartitionKey extends PartitionKeyBuilder<Buildable> { // 分区键构建类，用于设置操作的分区键

    private PartitionKey(@Nullable String namespaceName, String tableName) { // 私有构造函数，接收命名空间和表名
      super(namespaceName, tableName); // 调用父类构造函数，保存命名空间和表名
    }

    @Override
    public Buildable partitionKey(Key partitionKey) { // 设置分区键，返回Buildable构建器
      checkNotNull(partitionKey); // 校验分区键不为空
      return new Buildable(namespaceName, tableName, partitionKey); // 创建Buildable构建器实例
    }
  }

  public static class Buildable extends OperationBuilder.Buildable<Upsert> // 可构建类，用于设置Upsert操作的所有参数，包括簇键、值和属性
      implements ClusteringKey<Buildable>, // 实现簇键接口，支持设置簇键
          Values<Buildable>, // 实现值接口，支持设置列值
          Attribute<Buildable>, // 实现属性接口，支持设置操作属性
          AbacReadTagAttribute<Buildable>, // 实现ABAC读标签接口，支持设置ABAC读标签
          AbacWriteTagAttribute<Buildable> { // 实现ABAC写标签接口，支持设置ABAC写标签
    final Map<String, Column<?>> columns = new LinkedHashMap<>(); // 列值映射，使用LinkedHashMap保持插入顺序，存储所有要插入或更新的列
    @Nullable Key clusteringKey; // 簇键，可为null，用于定位分区内的特定行
    final Map<String, String> attributes = new HashMap<>(); // 操作属性映射，存储操作相关的元数据和ABAC标签

    private Buildable(@Nullable String namespace, String table, Key partitionKey) { // 私有构造函数，接收命名空间、表名和分区键
      super(namespace, table, partitionKey); // 调用父类构造函数，保存基本操作信息
    }

    @Override
    public Buildable clusteringKey(Key clusteringKey) { // 设置簇键
      checkNotNull(clusteringKey); // 校验簇键不为空
      this.clusteringKey = clusteringKey; // 保存簇键
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable attribute(String name, String value) { // 设置单个属性
      checkNotNull(name); // 校验属性名不为空
      checkNotNull(value); // 校验属性值不为空
      attributes.put(name, value); // 将属性名值对存入属性映射
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable attributes(Map<String, String> attributes) { // 批量设置属性
      checkNotNull(attributes); // 校验属性映射不为空
      this.attributes.putAll(attributes); // 将所有属性添加到属性映射
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable readTag(String policyName, String readTag) { // 设置ABAC读标签
      checkNotNull(policyName); // 校验策略名称不为空
      checkNotNull(readTag); // 校验读标签不为空
      AbacOperationAttributes.setReadTag(attributes, policyName, readTag); // 通过ABAC操作属性工具设置读标签
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable writeTag(String policyName, String writeTag) { // 设置ABAC写标签
      checkNotNull(policyName); // 校验策略名称不为空
      checkNotNull(writeTag); // 校验写标签不为空
      AbacOperationAttributes.setWriteTag(attributes, policyName, writeTag); // 通过ABAC操作属性工具设置写标签
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable booleanValue(String columnName, boolean value) { // 设置布尔类型列值
      columns.put(columnName, BooleanColumn.of(columnName, value)); // 创建BooleanColumn并存入列映射
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable booleanValue(String columnName, @Nullable Boolean value) { // 设置可空的布尔类型列值
      if (value != null) { // 如果值不为null
        return booleanValue(columnName, value.booleanValue()); // 调用非空版本方法
      }
      columns.put(columnName, BooleanColumn.ofNull(columnName)); // 创建null值的BooleanColumn并存入列映射
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable intValue(String columnName, int value) { // 设置整数类型列值
      columns.put(columnName, IntColumn.of(columnName, value)); // 创建IntColumn并存入列映射
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable intValue(String columnName, @Nullable Integer value) { // 设置可空的整数类型列值
      if (value != null) { // 如果值不为null
        return intValue(columnName, value.intValue()); // 调用非空版本方法
      }
      columns.put(columnName, IntColumn.ofNull(columnName)); // 创建null值的IntColumn并存入列映射
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable bigIntValue(String columnName, long value) { // 设置长整数类型列值
      columns.put(columnName, BigIntColumn.of(columnName, value)); // 创建BigIntColumn并存入列映射
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable bigIntValue(String columnName, @Nullable Long value) { // 设置可空的长整数类型列值
      if (value != null) { // 如果值不为null
        return bigIntValue(columnName, value.longValue()); // 调用非空版本方法
      }
      columns.put(columnName, BigIntColumn.ofNull(columnName)); // 创建null值的BigIntColumn并存入列映射
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable floatValue(String columnName, float value) { // 设置浮点数类型列值
      columns.put(columnName, FloatColumn.of(columnName, value)); // 创建FloatColumn并存入列映射
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable floatValue(String columnName, @Nullable Float value) { // 设置可空的浮点数类型列值
      if (value != null) { // 如果值不为null
        return floatValue(columnName, value.floatValue()); // 调用非空版本方法
      }
      columns.put(columnName, FloatColumn.ofNull(columnName)); // 创建null值的FloatColumn并存入列映射
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable doubleValue(String columnName, double value) { // 设置双精度浮点数类型列值
      columns.put(columnName, DoubleColumn.of(columnName, value)); // 创建DoubleColumn并存入列映射
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable doubleValue(String columnName, @Nullable Double value) { // 设置可空的双精度浮点数类型列值
      if (value != null) { // 如果值不为null
        return doubleValue(columnName, value.doubleValue()); // 调用非空版本方法
      }
      columns.put(columnName, DoubleColumn.ofNull(columnName)); // 创建null值的DoubleColumn并存入列映射
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable textValue(String columnName, @Nullable String value) { // 设置文本类型列值
      columns.put(columnName, TextColumn.of(columnName, value)); // 创建TextColumn并存入列映射，支持null值
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable blobValue(String columnName, @Nullable byte[] value) { // 设置二进制大对象类型列值（字节数组形式）
      columns.put(columnName, BlobColumn.of(columnName, value)); // 创建BlobColumn并存入列映射，支持null值
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable blobValue(String columnName, @Nullable ByteBuffer value) { // 设置二进制大对象类型列值（ByteBuffer形式）
      columns.put(columnName, BlobColumn.of(columnName, value)); // 创建BlobColumn并存入列映射，支持null值
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable dateValue(String columnName, @Nullable LocalDate value) { // 设置日期类型列值
      columns.put(columnName, DateColumn.of(columnName, value)); // 创建DateColumn并存入列映射，支持null值
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable timeValue(String columnName, @Nullable LocalTime value) { // 设置时间类型列值
      columns.put(columnName, TimeColumn.of(columnName, value)); // 创建TimeColumn并存入列映射，支持null值
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable timestampValue(String columnName, @Nullable LocalDateTime value) { // 设置时间戳类型列值（本地日期时间）
      columns.put(columnName, TimestampColumn.of(columnName, value)); // 创建TimestampColumn并存入列映射，支持null值
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable timestampTZValue(String columnName, @Nullable Instant value) { // 设置带时区的时间戳类型列值
      columns.put(columnName, TimestampTZColumn.of(columnName, value)); // 创建TimestampTZColumn并存入列映射，支持null值
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable value(Column<?> column) { // 设置通用列值
      columns.put(column.getName(), column); // 将列以列名为键存入列映射
      return this; // 返回this以支持链式调用
    }

    @Override
    public Upsert build() { // 构建Upsert操作对象
      return new Upsert( // 创建并返回Upsert实例
          namespaceName, // 传入命名空间名称
          tableName, // 传入表名
          partitionKey, // 传入分区键
          clusteringKey, // 传入簇键
          ImmutableMap.copyOf(attributes), // 创建属性的不可变副本
          ImmutableMap.copyOf(columns)); // 创建列的不可变副本
    }
  }

  public static class BuildableFromExisting extends Buildable // 基于现有Upsert操作的构建类，用于修改现有操作
      implements OperationBuilder.Namespace<BuildableFromExisting>, // 实现命名空间接口，允许修改命名空间
          OperationBuilder.Table<BuildableFromExisting>, // 实现表接口，允许修改表名
          OperationBuilder.PartitionKey<BuildableFromExisting>, // 实现分区键接口，允许修改分区键
          ClearClusteringKey<BuildableFromExisting>, // 实现清除簇键接口，允许清除簇键
          ClearValues<BuildableFromExisting>, // 实现清除值接口，允许清除列值
          ClearNamespace<BuildableFromExisting>, // 实现清除命名空间接口，允许清除命名空间
          ClearAttribute<BuildableFromExisting>, // 实现清除属性接口，允许清除属性
          ClearAbacReadTagAttribute<BuildableFromExisting>, // 实现清除ABAC读标签接口，允许清除读标签
          ClearAbacWriteTagAttribute<BuildableFromExisting> { // 实现清除ABAC写标签接口，允许清除写标签

    BuildableFromExisting(Upsert upsert) { // 构造函数，接收现有Upsert操作
      super( // 调用父类构造函数
          upsert.forNamespace().orElse(null), // 从现有操作获取命名空间，可能为null
          upsert.forTable().orElse(null), // 从现有操作获取表名，可能为null
          upsert.getPartitionKey()); // 从现有操作获取分区键
      this.clusteringKey = upsert.getClusteringKey().orElse(null); // 从现有操作获取簇键，可能为null
      this.columns.putAll(upsert.getColumns()); // 从现有操作复制所有列
      this.attributes.putAll(upsert.getAttributes()); // 从现有操作复制所有属性
    }

    @Override
    public BuildableFromExisting namespace(String namespaceName) { // 修改命名空间
      checkNotNull(namespaceName); // 校验命名空间名称不为空
      this.namespaceName = namespaceName; // 更新命名空间名称
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting table(String tableName) { // 修改表名
      checkNotNull(tableName); // 校验表名不为空
      this.tableName = tableName; // 更新表名
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting partitionKey(Key partitionKey) { // 修改分区键
      checkNotNull(partitionKey); // 校验分区键不为空
      this.partitionKey = partitionKey; // 更新分区键
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting clusteringKey(Key clusteringKey) { // 修改簇键
      super.clusteringKey(clusteringKey); // 调用父类方法设置簇键
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting attribute(String name, String value) { // 设置单个属性
      super.attribute(name, value); // 调用父类方法设置属性
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting attributes(Map<String, String> attributes) { // 批量设置属性
      super.attributes(attributes); // 调用父类方法批量设置属性
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable readTag(String policyName, String readTag) { // 设置ABAC读标签
      super.readTag(policyName, readTag); // 调用父类方法设置读标签
      return this; // 返回this以支持链式调用
    }

    @Override
    public Buildable writeTag(String policyName, String writeTag) { // 设置ABAC写标签
      super.writeTag(policyName, writeTag); // 调用父类方法设置写标签
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting booleanValue(String columnName, boolean value) { // 设置布尔类型列值
      super.booleanValue(columnName, value); // 调用父类方法设置布尔值
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting booleanValue(String columnName, @Nullable Boolean value) { // 设置可空的布尔类型列值
      super.booleanValue(columnName, value); // 调用父类方法设置可空布尔值
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting intValue(String columnName, int value) { // 设置整数类型列值
      super.intValue(columnName, value); // 调用父类方法设置整数值
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting intValue(String columnName, @Nullable Integer value) { // 设置可空的整数类型列值
      super.intValue(columnName, value); // 调用父类方法设置可空整数值
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting bigIntValue(String columnName, long value) { // 设置长整数类型列值
      super.bigIntValue(columnName, value); // 调用父类方法设置长整数值
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting bigIntValue(String columnName, @Nullable Long value) { // 设置可空的长整数类型列值
      super.bigIntValue(columnName, value); // 调用父类方法设置可空长整数值
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting floatValue(String columnName, float value) { // 设置浮点数类型列值
      super.floatValue(columnName, value); // 调用父类方法设置浮点数值
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting floatValue(String columnName, @Nullable Float value) { // 设置可空的浮点数类型列值
      super.floatValue(columnName, value); // 调用父类方法设置可空浮点数值
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting doubleValue(String columnName, double value) { // 设置双精度浮点数类型列值
      super.doubleValue(columnName, value); // 调用父类方法设置双精度浮点数值
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting doubleValue(String columnName, @Nullable Double value) { // 设置可空的双精度浮点数类型列值
      super.doubleValue(columnName, value); // 调用父类方法设置可空双精度浮点数值
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting textValue(String columnName, @Nullable String value) { // 设置文本类型列值
      super.textValue(columnName, value); // 调用父类方法设置文本值
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting blobValue(String columnName, @Nullable byte[] value) { // 设置二进制大对象类型列值（字节数组形式）
      super.blobValue(columnName, value); // 调用父类方法设置二进制大对象值
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting blobValue(String columnName, @Nullable ByteBuffer value) { // 设置二进制大对象类型列值（ByteBuffer形式）
      super.blobValue(columnName, value); // 调用父类方法设置二进制大对象值
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting dateValue(String columnName, @Nullable LocalDate value) { // 设置日期类型列值
      super.dateValue(columnName, value); // 调用父类方法设置日期值
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting timeValue(String columnName, @Nullable LocalTime value) { // 设置时间类型列值
      super.timeValue(columnName, value); // 调用父类方法设置时间值
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting timestampValue(String columnName, @Nullable LocalDateTime value) { // 设置时间戳类型列值（本地日期时间）
      super.timestampValue(columnName, value); // 调用父类方法设置时间戳值
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting timestampTZValue(String columnName, @Nullable Instant value) { // 设置带时区的时间戳类型列值
      super.timestampTZValue(columnName, value); // 调用父类方法设置带时区的时间戳值
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting value(Column<?> column) { // 设置通用列值
      super.value(column); // 调用父类方法设置列值
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting clearValues() { // 清除所有列值
      columns.clear(); // 清空列映射
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting clearValue(String columnName) { // 清除指定列的值
      columns.remove(columnName); // 从列映射中移除指定列
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting clearClusteringKey() { // 清除簇键
      this.clusteringKey = null; // 将簇键设为null
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting clearNamespace() { // 清除命名空间
      this.namespaceName = null; // 将命名空间设为null
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting clearAttributes() { // 清除所有属性
      attributes.clear(); // 清空属性映射
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting clearAttribute(String name) { // 清除指定属性
      attributes.remove(name); // 从属性映射中移除指定属性
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting clearReadTag(String policyName) { // 清除指定策略的ABAC读标签
      AbacOperationAttributes.clearReadTag(attributes, policyName); // 通过ABAC操作属性工具清除读标签
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting clearReadTags() { // 清除所有ABAC读标签
      AbacOperationAttributes.clearReadTags(attributes); // 通过ABAC操作属性工具清除所有读标签
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting clearWriteTag(String policyName) { // 清除指定策略的ABAC写标签
      AbacOperationAttributes.clearWriteTag(attributes, policyName); // 通过ABAC操作属性工具清除写标签
      return this; // 返回this以支持链式调用
    }

    @Override
    public BuildableFromExisting clearWriteTags() { // 清除所有ABAC写标签
      AbacOperationAttributes.clearWriteTags(attributes); // 通过ABAC操作属性工具清除所有写标签
      return this; // 返回this以支持链式调用
    }
  }
}
