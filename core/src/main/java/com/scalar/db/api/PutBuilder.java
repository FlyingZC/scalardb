package com.scalar.db.api;

import static com.google.common.base.Preconditions.checkNotNull;

import com.google.common.collect.ImmutableMap;
import com.scalar.db.api.OperationBuilder.Attribute;
import com.scalar.db.api.OperationBuilder.ClearAttribute;
import com.scalar.db.api.OperationBuilder.ClearClusteringKey;
import com.scalar.db.api.OperationBuilder.ClearCondition;
import com.scalar.db.api.OperationBuilder.ClearNamespace;
import com.scalar.db.api.OperationBuilder.ClearValues;
import com.scalar.db.api.OperationBuilder.ClusteringKey;
import com.scalar.db.api.OperationBuilder.Condition;
import com.scalar.db.api.OperationBuilder.Consistency;
import com.scalar.db.api.OperationBuilder.ImplicitPreReadEnabled;
import com.scalar.db.api.OperationBuilder.InsertModeEnabled;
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
import com.scalar.db.transaction.consensuscommit.ConsensusCommitOperationAttributes;
import java.nio.ByteBuffer;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nullable;

public class PutBuilder { // Put操作构建器类，用于通过流式API构建Put操作对象，支持链式调用构建完整的Put操作配置

  public static class Namespace // 内部静态类：命名空间构建器，作为PutBuilder的入口点，用于指定操作的命名空间
      implements OperationBuilder.Namespace<Table>, OperationBuilder.Table<PartitionKey> { // 实现命名空间和表的构建接口，支持链式调用

    Namespace() {} // 私有构造函数，防止外部直接实例化，只能通过PutBuilder的静态方法或工厂创建

    @Override
    public Table namespace(String namespaceName) { // 设置命名空间名称，返回Table构建器继续链式调用
      checkNotNull(namespaceName); // 校验命名空间名称不为空，使用Guava的Preconditions工具
      return new Table(namespaceName); // 创建并返回Table构建器实例，传入命名空间名称
    }

    @Override
    public PartitionKey table(String tableName) { // 直接设置表名（跳过命名空间），返回PartitionKey构建器
      checkNotNull(tableName); // 校验表名不为空
      return new PartitionKey(null, tableName); // 创建PartitionKey构建器，命名空间为null，仅设置表名
    }
  }

  public static class Table extends TableBuilder<PartitionKey> { // 内部静态类：表构建器，继承自TableBuilder基类，用于指定操作的表名

    private Table(String namespaceName) { // 私有构造函数，接收命名空间名称
      super(namespaceName); // 调用父类TableBuilder的构造函数，初始化命名空间
    }

    @Override
    public PartitionKey table(String tableName) { // 设置表名，返回PartitionKey构建器继续链式调用
      checkNotNull(tableName); // 校验表名不为空
      return new PartitionKey(namespace, tableName); // 创建PartitionKey构建器，传入已设置的命名空间和当前表名
    }
  }

  public static class PartitionKey extends PartitionKeyBuilder<Buildable> { // 内部静态类：分区键构建器，继承自PartitionKeyBuilder基类，用于设置Put操作的分区键

    private PartitionKey(@Nullable String namespaceName, String tableName) { // 私有构造函数，接收命名空间名称和表名
      super(namespaceName, tableName); // 调用父类PartitionKeyBuilder的构造函数，初始化命名空间和表名
    }

    @Override
    public Buildable partitionKey(Key partitionKey) { // 设置分区键，返回Buildable构建器继续链式调用
      checkNotNull(partitionKey); // 校验分区键不为空
      return new Buildable(namespaceName, tableName, partitionKey); // 创建Buildable构建器，传入所有已设置的信息和分区键
    }
  }

  public static class Buildable extends OperationBuilder.Buildable<Put> // 内部静态类：可构建的Put操作对象，继承自OperationBuilder.Buildable，是PutBuilder的核心构建类
      implements ClusteringKey<Buildable>, // 实现聚类键接口，支持设置聚类键
          Consistency<Buildable>, // 实现一致性接口，支持设置一致性级别
          Attribute<Buildable>, // 实现属性接口，支持设置操作属性
          Condition<Buildable>, // 实现条件接口，支持设置条件更新
          Values<Buildable>, // 实现值接口，支持设置各种类型的列值
          ImplicitPreReadEnabled<Buildable>, // 实现隐式预读接口，用于Consensus Commit事务
          InsertModeEnabled<Buildable> { // 实现插入模式接口，用于Consensus Commit事务
    final Map<String, Column<?>> columns = new LinkedHashMap<>(); // 存储Put操作的所有列值，使用LinkedHashMap保持插入顺序，键为列名，值为Column对象
    @Nullable Key clusteringKey; // 聚类键，用于标识分区内的行，可为空（当表只有分区键时）
    @Nullable com.scalar.db.api.Consistency consistency; // 一致性级别，决定读写的一致性保证
    final Map<String, String> attributes = new HashMap<>(); // 操作属性映射，存储各种操作级别的配置属性
    @Nullable MutationCondition condition; // 条件更新条件，用于实现条件Put操作

    private Buildable(@Nullable String namespace, String table, Key partitionKey) { // 私有构造函数，接收命名空间、表名和分区键
      super(namespace, table, partitionKey); // 调用父类OperationBuilder.Buildable的构造函数，初始化基本信息
    }

    @Override
    public Buildable clusteringKey(Key clusteringKey) { // 设置聚类键，用于标识分区内的特定行
      checkNotNull(clusteringKey); // 校验聚类键不为空
      this.clusteringKey = clusteringKey; // 保存聚类键到成员变量
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable consistency(com.scalar.db.api.Consistency consistency) { // 设置一致性级别，决定操作的一致性保证
      checkNotNull(consistency); // 校验一致性级别不为空
      this.consistency = consistency; // 保存一致性级别到成员变量
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable attribute(String name, String value) { // 设置单个操作属性
      checkNotNull(name); // 校验属性名不为空
      checkNotNull(value); // 校验属性值不为空
      attributes.put(name, value); // 将属性名值对添加到attributes映射中
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable attributes(Map<String, String> attributes) { // 批量设置操作属性
      checkNotNull(attributes); // 校验属性映射不为空
      this.attributes.putAll(attributes); // 将所有属性添加到当前attributes映射中
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable condition(MutationCondition condition) { // 设置条件更新条件
      checkNotNull(condition); // 校验条件不为空
      this.condition = condition; // 保存条件到成员变量
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable booleanValue(String columnName, boolean value) { // 设置布尔类型的列值（基本类型版本）
      columns.put(columnName, BooleanColumn.of(columnName, value)); // 创建BooleanColumn对象并存入columns映射
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable booleanValue(String columnName, @Nullable Boolean value) { // 设置布尔类型的列值（包装类型版本，支持null）
      if (value != null) { // 如果值不为null
        return booleanValue(columnName, value.booleanValue()); // 调用基本类型版本的方法处理
      }
      columns.put(columnName, BooleanColumn.ofNull(columnName)); // 创建null值的BooleanColumn对象并存入columns映射
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable intValue(String columnName, int value) { // 设置整数类型的列值（基本类型版本）
      columns.put(columnName, IntColumn.of(columnName, value)); // 创建IntColumn对象并存入columns映射
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable intValue(String columnName, @Nullable Integer value) { // 设置整数类型的列值（包装类型版本，支持null）
      if (value != null) { // 如果值不为null
        return intValue(columnName, value.intValue()); // 调用基本类型版本的方法处理
      }
      columns.put(columnName, IntColumn.ofNull(columnName)); // 创建null值的IntColumn对象并存入columns映射
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable bigIntValue(String columnName, long value) { // 设置长整数类型的列值（基本类型版本）
      columns.put(columnName, BigIntColumn.of(columnName, value)); // 创建BigIntColumn对象并存入columns映射
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable bigIntValue(String columnName, @Nullable Long value) { // 设置长整数类型的列值（包装类型版本，支持null）
      if (value != null) { // 如果值不为null
        return bigIntValue(columnName, value.longValue()); // 调用基本类型版本的方法处理
      }
      columns.put(columnName, BigIntColumn.ofNull(columnName)); // 创建null值的BigIntColumn对象并存入columns映射
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable floatValue(String columnName, float value) { // 设置浮点数类型的列值（基本类型版本）
      columns.put(columnName, FloatColumn.of(columnName, value)); // 创建FloatColumn对象并存入columns映射
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable floatValue(String columnName, @Nullable Float value) { // 设置浮点数类型的列值（包装类型版本，支持null）
      if (value != null) { // 如果值不为null
        return floatValue(columnName, value.floatValue()); // 调用基本类型版本的方法处理
      }
      columns.put(columnName, FloatColumn.ofNull(columnName)); // 创建null值的FloatColumn对象并存入columns映射
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable doubleValue(String columnName, double value) { // 设置双精度浮点数类型的列值（基本类型版本）
      columns.put(columnName, DoubleColumn.of(columnName, value)); // 创建DoubleColumn对象并存入columns映射
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable doubleValue(String columnName, @Nullable Double value) { // 设置双精度浮点数类型的列值（包装类型版本，支持null）
      if (value != null) { // 如果值不为null
        return doubleValue(columnName, value.doubleValue()); // 调用基本类型版本的方法处理
      }
      columns.put(columnName, DoubleColumn.ofNull(columnName)); // 创建null值的DoubleColumn对象并存入columns映射
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable textValue(String columnName, @Nullable String value) { // 设置文本类型的列值
      columns.put(columnName, TextColumn.of(columnName, value)); // 创建TextColumn对象并存入columns映射
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable blobValue(String columnName, @Nullable byte[] value) { // 设置二进制大对象类型的列值（字节数组版本）
      columns.put(columnName, BlobColumn.of(columnName, value)); // 创建BlobColumn对象并存入columns映射
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable blobValue(String columnName, @Nullable ByteBuffer value) { // 设置二进制大对象类型的列值（ByteBuffer版本）
      columns.put(columnName, BlobColumn.of(columnName, value)); // 创建BlobColumn对象并存入columns映射
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable dateValue(String columnName, @Nullable LocalDate value) { // 设置日期类型的列值
      columns.put(columnName, DateColumn.of(columnName, value)); // 创建DateColumn对象并存入columns映射
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable timeValue(String columnName, @Nullable LocalTime value) { // 设置时间类型的列值
      columns.put(columnName, TimeColumn.of(columnName, value)); // 创建TimeColumn对象并存入columns映射
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable timestampValue(String columnName, @Nullable LocalDateTime value) { // 设置时间戳类型的列值（本地日期时间）
      columns.put(columnName, TimestampColumn.of(columnName, value)); // 创建TimestampColumn对象并存入columns映射
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable timestampTZValue(String columnName, @Nullable Instant value) { // 设置带时区的时间戳类型的列值
      columns.put(columnName, TimestampTZColumn.of(columnName, value)); // 创建TimestampTZColumn对象并存入columns映射
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable value(Column<?> column) { // 直接设置Column对象，提供更灵活的列值设置方式
      columns.put(column.getName(), column); // 将Column对象存入columns映射，使用列名作为键
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable disableImplicitPreRead() { // 禁用隐式预读功能，用于Consensus Commit事务
      ConsensusCommitOperationAttributes.disableImplicitPreRead(attributes); // 调用ConsensusCommitOperationAttributes工具类设置禁用标志
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable enableImplicitPreRead() { // 启用隐式预读功能，用于Consensus Commit事务
      ConsensusCommitOperationAttributes.enableImplicitPreRead(attributes); // 调用ConsensusCommitOperationAttributes工具类设置启用标志
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable implicitPreReadEnabled(boolean implicitPreReadEnabled) { // 设置隐式预读功能的启用状态
      if (implicitPreReadEnabled) { // 如果需要启用
        ConsensusCommitOperationAttributes.enableImplicitPreRead(attributes); // 调用工具类设置启用标志
      } else { // 如果需要禁用
        ConsensusCommitOperationAttributes.disableImplicitPreRead(attributes); // 调用工具类设置禁用标志
      }
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable disableInsertMode() { // 禁用插入模式，用于Consensus Commit事务
      ConsensusCommitOperationAttributes.disableInsertMode(attributes); // 调用ConsensusCommitOperationAttributes工具类设置禁用标志
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable enableInsertMode() { // 启用插入模式，用于Consensus Commit事务
      ConsensusCommitOperationAttributes.enableInsertMode(attributes); // 调用ConsensusCommitOperationAttributes工具类设置启用标志
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable insertModeEnabled(boolean insertModeEnabled) { // 设置插入模式的启用状态
      if (insertModeEnabled) { // 如果需要启用
        ConsensusCommitOperationAttributes.enableInsertMode(attributes); // 调用工具类设置启用标志
      } else { // 如果需要禁用
        ConsensusCommitOperationAttributes.disableInsertMode(attributes); // 调用工具类设置禁用标志
      }
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Put build() { // 构建最终的Put操作对象，结束构建器链式调用
      return new Put( // 创建Put对象，传入所有配置参数
          namespaceName, // 命名空间名称
          tableName, // 表名
          partitionKey, // 分区键
          clusteringKey, // 聚类键
          consistency, // 一致性级别
          ImmutableMap.copyOf(attributes), // 不可复制的属性映射副本
          condition, // 条件更新条件
          columns); // 列值映射
    }
  }

  public static class BuildableFromExisting extends Buildable // 内部静态类：基于现有Put对象的构建器，继承自Buildable，用于修改现有Put操作
      implements OperationBuilder.Namespace<BuildableFromExisting>, // 实现命名空间接口，支持重新设置命名空间
          OperationBuilder.Table<BuildableFromExisting>, // 实现表接口，支持重新设置表名
          OperationBuilder.PartitionKey<BuildableFromExisting>, // 实现分区键接口，支持重新设置分区键
          ClearClusteringKey<BuildableFromExisting>, // 实现清除聚类键接口，支持清除已设置的聚类键
          ClearValues<BuildableFromExisting>, // 实现清除值接口，支持清除已设置的列值
          ClearCondition<BuildableFromExisting>, // 实现清除条件接口，支持清除已设置的条件
          ClearNamespace<BuildableFromExisting>, // 实现清除命名空间接口，支持清除已设置的命名空间
          ClearAttribute<BuildableFromExisting> { // 实现清除属性接口，支持清除已设置的属性

    BuildableFromExisting(Put put) { // 构造函数，接收一个现有的Put对象作为基础
      super(put.forNamespace().orElse(null), put.forTable().orElse(null), put.getPartitionKey()); // 调用父类构造函数，初始化基本信息
      this.clusteringKey = put.getClusteringKey().orElse(null); // 从现有Put对象复制聚类键
      this.columns.putAll(put.getColumns()); // 从现有Put对象复制所有列值
      this.consistency = put.getConsistency(); // 从现有Put对象复制一致性级别
      this.condition = put.getCondition().orElse(null); // 从现有Put对象复制条件更新条件
      this.attributes.putAll(put.getAttributes()); // 从现有Put对象复制所有属性
    }

    @Override
    public BuildableFromExisting namespace(String namespaceName) { // 重新设置命名空间名称
      checkNotNull(namespaceName); // 校验命名空间名称不为空
      this.namespaceName = namespaceName; // 更新命名空间名称
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting table(String tableName) { // 重新设置表名
      checkNotNull(tableName); // 校验表名不为空
      this.tableName = tableName; // 更新表名
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting partitionKey(Key partitionKey) { // 重新设置分区键
      checkNotNull(partitionKey); // 校验分区键不为空
      this.partitionKey = partitionKey; // 更新分区键
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting clusteringKey(Key clusteringKey) { // 重新设置聚类键
      super.clusteringKey(clusteringKey); // 调用父类Buildable的clusteringKey方法
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting consistency(com.scalar.db.api.Consistency consistency) { // 重新设置一致性级别
      super.consistency(consistency); // 调用父类Buildable的consistency方法
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting attribute(String name, String value) { // 设置单个操作属性
      super.attribute(name, value); // 调用父类Buildable的attribute方法
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting attributes(Map<String, String> attributes) { // 批量设置操作属性
      super.attributes(attributes); // 调用父类Buildable的attributes方法
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting condition(MutationCondition condition) { // 重新设置条件更新条件
      super.condition(condition); // 调用父类Buildable的condition方法
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting booleanValue(String columnName, boolean value) { // 设置布尔类型的列值（基本类型版本）
      super.booleanValue(columnName, value); // 调用父类Buildable的booleanValue方法
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting booleanValue(String columnName, @Nullable Boolean value) { // 设置布尔类型的列值（包装类型版本）
      super.booleanValue(columnName, value); // 调用父类Buildable的booleanValue方法
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting intValue(String columnName, int value) { // 设置整数类型的列值（基本类型版本）
      super.intValue(columnName, value); // 调用父类Buildable的intValue方法
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting intValue(String columnName, @Nullable Integer value) { // 设置整数类型的列值（包装类型版本）
      super.intValue(columnName, value); // 调用父类Buildable的intValue方法
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting bigIntValue(String columnName, long value) { // 设置长整数类型的列值（基本类型版本）
      super.bigIntValue(columnName, value); // 调用父类Buildable的bigIntValue方法
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting bigIntValue(String columnName, @Nullable Long value) { // 设置长整数类型的列值（包装类型版本）
      super.bigIntValue(columnName, value); // 调用父类Buildable的bigIntValue方法
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting floatValue(String columnName, float value) { // 设置浮点数类型的列值（基本类型版本）
      super.floatValue(columnName, value); // 调用父类Buildable的floatValue方法
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting floatValue(String columnName, @Nullable Float value) { // 设置浮点数类型的列值（包装类型版本）
      super.floatValue(columnName, value); // 调用父类Buildable的floatValue方法
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting doubleValue(String columnName, double value) { // 设置双精度浮点数类型的列值（基本类型版本）
      super.doubleValue(columnName, value); // 调用父类Buildable的doubleValue方法
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting doubleValue(String columnName, @Nullable Double value) { // 设置双精度浮点数类型的列值（包装类型版本）
      super.doubleValue(columnName, value); // 调用父类Buildable的doubleValue方法
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting textValue(String columnName, @Nullable String value) { // 设置文本类型的列值
      super.textValue(columnName, value); // 调用父类Buildable的textValue方法
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting blobValue(String columnName, @Nullable byte[] value) { // 设置二进制大对象类型的列值（字节数组版本）
      super.blobValue(columnName, value); // 调用父类Buildable的blobValue方法
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting blobValue(String columnName, @Nullable ByteBuffer value) { // 设置二进制大对象类型的列值（ByteBuffer版本）
      super.blobValue(columnName, value); // 调用父类Buildable的blobValue方法
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting dateValue(String columnName, @Nullable LocalDate value) { // 设置日期类型的列值
      super.dateValue(columnName, value); // 调用父类Buildable的dateValue方法
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting timeValue(String columnName, @Nullable LocalTime value) { // 设置时间类型的列值
      super.timeValue(columnName, value); // 调用父类Buildable的timeValue方法
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting timestampValue(String columnName, @Nullable LocalDateTime value) { // 设置时间戳类型的列值
      super.timestampValue(columnName, value); // 调用父类Buildable的timestampValue方法
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting timestampTZValue(String columnName, @Nullable Instant value) { // 设置带时区的时间戳类型的列值
      super.timestampTZValue(columnName, value); // 调用父类Buildable的timestampTZValue方法
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting value(Column<?> column) { // 直接设置Column对象
      super.value(column); // 调用父类Buildable的value方法
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting clearValues() { // 清除所有已设置的列值
      columns.clear(); // 清空columns映射中的所有列
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting clearValue(String columnName) { // 清除指定列名的列值
      columns.remove(columnName); // 从columns映射中移除指定列
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting clearClusteringKey() { // 清除已设置的聚类键
      this.clusteringKey = null; // 将聚类键设置为null
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting clearCondition() { // 清除已设置的条件更新条件
      this.condition = null; // 将条件设置为null
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting clearNamespace() { // 清除已设置的命名空间
      this.namespaceName = null; // 将命名空间名称设置为null
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting clearAttributes() { // 清除所有已设置的属性
      attributes.clear(); // 清空attributes映射中的所有属性
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting clearAttribute(String name) { // 清除指定名称的属性
      attributes.remove(name); // 从attributes映射中移除指定属性
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting disableImplicitPreRead() { // 禁用隐式预读功能
      super.disableImplicitPreRead(); // 调用父类Buildable的disableImplicitPreRead方法
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting enableImplicitPreRead() { // 启用隐式预读功能
      super.enableImplicitPreRead(); // 调用父类Buildable的enableImplicitPreRead方法
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting implicitPreReadEnabled(boolean implicitPreReadEnabled) { // 设置隐式预读功能的启用状态
      super.implicitPreReadEnabled(implicitPreReadEnabled); // 调用父类Buildable的implicitPreReadEnabled方法
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting disableInsertMode() { // 禁用插入模式
      super.disableInsertMode(); // 调用父类Buildable的disableInsertMode方法
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting enableInsertMode() { // 启用插入模式
      super.enableInsertMode(); // 调用父类Buildable的enableInsertMode方法
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting insertModeEnabled(boolean insertModeEnabled) { // 设置插入模式的启用状态
      super.insertModeEnabled(insertModeEnabled); // 调用父类Buildable的insertModeEnabled方法
      return this; // 返回当前对象，支持链式调用
    }
  }
}
