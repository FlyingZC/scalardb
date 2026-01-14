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
import com.scalar.db.api.OperationBuilder.ClearCondition;
import com.scalar.db.api.OperationBuilder.ClearNamespace;
import com.scalar.db.api.OperationBuilder.ClearValues;
import com.scalar.db.api.OperationBuilder.ClusteringKey;
import com.scalar.db.api.OperationBuilder.Condition;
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

public class UpdateBuilder { // Update操作构建器类，采用流式API设计模式，用于构建Update对象，支持链式调用设置命名空间、表名、分区键、聚簇键、更新值、条件等参数，是ScalarDB框架中实现Update操作的核心工厂类

  public static class Namespace // 命名空间构建类，作为UpdateBuilder的入口点，实现OperationBuilder.Namespace和OperationBuilder.Table接口，提供设置命名空间和表名的流式API
      implements OperationBuilder.Namespace<Table>, OperationBuilder.Table<PartitionKey> {

    Namespace() {} // 私有构造函数，防止外部直接实例化，只能通过UpdateBuilder访问

    @Override
    public Table namespace(String namespaceName) { // 设置命名空间名称，返回Table构建器以继续链式调用，参数为命名空间名称字符串
      checkNotNull(namespaceName); // 校验命名空间名称不为空，使用Guava的Preconditions工具
      return new Table(namespaceName); // 创建并返回Table构建器实例，传入命名空间名称
    }

    @Override
    public PartitionKey table(String tableName) { // 直接设置表名而不设置命名空间，返回PartitionKey构建器，参数为表名字符串
      checkNotNull(tableName); // 校验表名不为空
      return new PartitionKey(null, tableName); // 创建并返回PartitionKey构建器实例，命名空间为null，传入表名
    }
  }

  public static class Table extends TableBuilder<PartitionKey> { // 表构建类，继承自TableBuilder，用于在已设置命名空间的情况下设置表名，返回PartitionKey构建器

    private Table(String namespaceName) { // 私有构造函数，接收命名空间名称
      super(namespaceName); // 调用父类TableBuilder的构造函数，传入命名空间名称
    }

    @Override
    public PartitionKey table(String tableName) { // 设置表名，返回PartitionKey构建器，参数为表名字符串
      checkNotNull(tableName); // 校验表名不为空
      return new PartitionKey(namespace, tableName); // 创建并返回PartitionKey构建器实例，传入父类的命名空间和当前表名
    }
  }

  public static class PartitionKey extends PartitionKeyBuilder<Buildable> { // 分区键构建类，继承自PartitionKeyBuilder，用于设置分区键，返回Buildable构建器以继续设置其他参数

    private PartitionKey(@Nullable String namespaceName, String tableName) { // 私有构造函数，接收命名空间名称和表名
      super(namespaceName, tableName); // 调用父类PartitionKeyBuilder的构造函数，传入命名空间和表名
    }

    @Override
    public Buildable partitionKey(Key partitionKey) { // 设置分区键，返回Buildable构建器，参数为Key类型的分区键对象
      checkNotNull(partitionKey); // 校验分区键不为空
      return new Buildable(namespaceName, tableName, partitionKey); // 创建并返回Buildable构建器实例，传入命名空间、表名和分区键
    }
  }

  public static class Buildable extends OperationBuilder.Buildable<Update> // 可构建类，继承自OperationBuilder.Buildable，实现多个接口以支持设置聚簇键、条件、更新值、属性、ABAC标签等参数，是Update操作的主要构建类
      implements ClusteringKey<Buildable>,
          Condition<Buildable>,
          Values<Buildable>,
          Attribute<Buildable>,
          AbacReadTagAttribute<Buildable>,
          AbacWriteTagAttribute<Buildable> {
    final Map<String, Column<?>> columns = new LinkedHashMap<>(); // 使用LinkedHashMap存储要更新的列名和列值，保持插入顺序，用于构建Update对象时的columns参数
    @Nullable Key clusteringKey; // 聚簇键对象，可为null，用于标识表中特定行的聚簇键，在Update操作中用于精确定位要更新的行
    @Nullable MutationCondition condition; // 更新条件对象，可为null，用于实现条件更新，只有满足条件时才执行更新操作
    final Map<String, String> attributes = new HashMap<>(); // 使用HashMap存储操作属性，如ABAC标签、自定义属性等，用于构建Update对象时的attributes参数

    private Buildable(@Nullable String namespace, String table, Key partitionKey) { // 私有构造函数，接收命名空间、表名和分区键
      super(namespace, table, partitionKey); // 调用父类OperationBuilder.Buildable的构造函数，设置命名空间、表名和分区键
    }

    @Override
    public Buildable clusteringKey(Key clusteringKey) { // 设置聚簇键，返回当前Buildable实例以支持链式调用，参数为Key类型的聚簇键对象
      checkNotNull(clusteringKey); // 校验聚簇键不为空
      this.clusteringKey = clusteringKey; // 将聚簇键赋值给成员变量
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public Buildable attribute(String name, String value) { // 添加单个属性到attributes映射中，返回当前Buildable实例，参数为属性名和属性值
      checkNotNull(name); // 校验属性名不为空
      checkNotNull(value); // 校验属性值不为空
      attributes.put(name, value); // 将属性名和属性值存入attributes映射
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public Buildable attributes(Map<String, String> attributes) { // 批量添加属性到attributes映射中，返回当前Buildable实例，参数为属性映射
      checkNotNull(attributes); // 校验属性映射不为空
      this.attributes.putAll(attributes); // 将所有属性添加到当前attributes映射中
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public Buildable readTag(String policyName, String readTag) { // 设置ABAC读取标签，用于基于属性的访问控制，返回当前Buildable实例，参数为策略名称和读取标签
      checkNotNull(policyName); // 校验策略名称不为空
      checkNotNull(readTag); // 校验读取标签不为空
      AbacOperationAttributes.setReadTag(attributes, policyName, readTag); // 调用AbacOperationAttributes工具类设置读取标签到attributes映射中
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public Buildable writeTag(String policyName, String writeTag) { // 设置ABAC写入标签，用于基于属性的访问控制，返回当前Buildable实例，参数为策略名称和写入标签
      checkNotNull(policyName); // 校验策略名称不为空
      checkNotNull(writeTag); // 校验写入标签不为空
      AbacOperationAttributes.setWriteTag(attributes, policyName, writeTag); // 调用AbacOperationAttributes工具类设置写入标签到attributes映射中
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public Buildable condition(MutationCondition condition) { // 设置更新条件，返回当前Buildable实例，参数为MutationCondition条件对象
      checkNotNull(condition); // 校验条件对象不为空
      this.condition = condition; // 将条件对象赋值给成员变量
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public Buildable booleanValue(String columnName, boolean value) { // 添加布尔类型的列值到columns映射中，返回当前Buildable实例，参数为列名和布尔值
      columns.put(columnName, BooleanColumn.of(columnName, value)); // 创建BooleanColumn对象并存入columns映射
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public Buildable booleanValue(String columnName, @Nullable Boolean value) { // 添加可空布尔类型的列值到columns映射中，返回当前Buildable实例，参数为列名和可空布尔值
      if (value != null) { // 如果布尔值不为null
        return booleanValue(columnName, value.booleanValue()); // 调用非可空版本的booleanValue方法
      }
      columns.put(columnName, BooleanColumn.ofNull(columnName)); // 如果布尔值为null，创建null值的BooleanColumn对象并存入columns映射
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public Buildable intValue(String columnName, int value) { // 添加整数类型的列值到columns映射中，返回当前Buildable实例，参数为列名和整数值
      columns.put(columnName, IntColumn.of(columnName, value)); // 创建IntColumn对象并存入columns映射
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public Buildable intValue(String columnName, @Nullable Integer value) { // 添加可空整数类型的列值到columns映射中，返回当前Buildable实例，参数为列名和可空整数值
      if (value != null) { // 如果整数值不为null
        return intValue(columnName, value.intValue()); // 调用非可空版本的intValue方法
      }
      columns.put(columnName, IntColumn.ofNull(columnName)); // 如果整数值为null，创建null值的IntColumn对象并存入columns映射
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public Buildable bigIntValue(String columnName, long value) { // 添加长整数类型的列值到columns映射中，返回当前Buildable实例，参数为列名和长整数值
      columns.put(columnName, BigIntColumn.of(columnName, value)); // 创建BigIntColumn对象并存入columns映射
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public Buildable bigIntValue(String columnName, @Nullable Long value) { // 添加可空长整数类型的列值到columns映射中，返回当前Buildable实例，参数为列名和可空长整数值
      if (value != null) { // 如果长整数值不为null
        return bigIntValue(columnName, value.longValue()); // 调用非可空版本的bigIntValue方法
      }
      columns.put(columnName, BigIntColumn.ofNull(columnName)); // 如果长整数值为null，创建null值的BigIntColumn对象并存入columns映射
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public Buildable floatValue(String columnName, float value) { // 添加浮点数类型的列值到columns映射中，返回当前Buildable实例，参数为列名和浮点数值
      columns.put(columnName, FloatColumn.of(columnName, value)); // 创建FloatColumn对象并存入columns映射
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public Buildable floatValue(String columnName, @Nullable Float value) { // 添加可空浮点数类型的列值到columns映射中，返回当前Buildable实例，参数为列名和可空浮点数值
      if (value != null) { // 如果浮点数值不为null
        return floatValue(columnName, value.floatValue()); // 调用非可空版本的floatValue方法
      }
      columns.put(columnName, FloatColumn.ofNull(columnName)); // 如果浮点数值为null，创建null值的FloatColumn对象并存入columns映射
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public Buildable doubleValue(String columnName, double value) { // 添加双精度浮点数类型的列值到columns映射中，返回当前Buildable实例，参数为列名和双精度浮点数值
      columns.put(columnName, DoubleColumn.of(columnName, value)); // 创建DoubleColumn对象并存入columns映射
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public Buildable doubleValue(String columnName, @Nullable Double value) { // 添加可空双精度浮点数类型的列值到columns映射中，返回当前Buildable实例，参数为列名和可空双精度浮点数值
      if (value != null) { // 如果双精度浮点数值不为null
        return doubleValue(columnName, value.doubleValue()); // 调用非可空版本的doubleValue方法
      }
      columns.put(columnName, DoubleColumn.ofNull(columnName)); // 如果双精度浮点数值为null，创建null值的DoubleColumn对象并存入columns映射
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public Buildable textValue(String columnName, @Nullable String value) { // 添加文本类型的列值到columns映射中，返回当前Buildable实例，参数为列名和可空文本值
      columns.put(columnName, TextColumn.of(columnName, value)); // 创建TextColumn对象并存入columns映射，支持null值
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public Buildable blobValue(String columnName, @Nullable byte[] value) { // 添加二进制大对象类型的列值到columns映射中，返回当前Buildable实例，参数为列名和可空字节数组
      columns.put(columnName, BlobColumn.of(columnName, value)); // 创建BlobColumn对象并存入columns映射，支持null值
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public Buildable blobValue(String columnName, @Nullable ByteBuffer value) { // 添加二进制大对象类型的列值到columns映射中，返回当前Buildable实例，参数为列名和可空ByteBuffer
      columns.put(columnName, BlobColumn.of(columnName, value)); // 创建BlobColumn对象并存入columns映射，支持null值
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public Buildable dateValue(String columnName, @Nullable LocalDate value) { // 添加日期类型的列值到columns映射中，返回当前Buildable实例，参数为列名和可空LocalDate值
      columns.put(columnName, DateColumn.of(columnName, value)); // 创建DateColumn对象并存入columns映射，支持null值
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public Buildable timeValue(String columnName, @Nullable LocalTime value) { // 添加时间类型的列值到columns映射中，返回当前Buildable实例，参数为列名和可空LocalTime值
      columns.put(columnName, TimeColumn.of(columnName, value)); // 创建TimeColumn对象并存入columns映射，支持null值
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public Buildable timestampValue(String columnName, @Nullable LocalDateTime value) { // 添加时间戳类型的列值到columns映射中，返回当前Buildable实例，参数为列名和可空LocalDateTime值
      columns.put(columnName, TimestampColumn.of(columnName, value)); // 创建TimestampColumn对象并存入columns映射，支持null值
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public Buildable timestampTZValue(String columnName, @Nullable Instant value) { // 添加带时区时间戳类型的列值到columns映射中，返回当前Buildable实例，参数为列名和可空Instant值
      columns.put(columnName, TimestampTZColumn.of(columnName, value)); // 创建TimestampTZColumn对象并存入columns映射，支持null值
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public Buildable value(Column<?> column) { // 添加通用类型的列值到columns映射中，返回当前Buildable实例，参数为Column对象
      columns.put(column.getName(), column); // 将列对象以其名称为键存入columns映射
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public Update build() { // 构建并返回Update对象，这是构建链的终点方法
      return new Update( // 创建Update对象，传入命名空间、表名、分区键、聚簇键、属性、条件和更新列
          namespaceName, // 命名空间名称，从父类继承
          tableName, // 表名，从父类继承
          partitionKey, // 分区键，从父类继承
          clusteringKey, // 聚簇键，当前Buildable实例的成员变量
          ImmutableMap.copyOf(attributes), // 使用ImmutableMap.copyOf创建不可变的属性映射副本，确保线程安全
          condition, // 更新条件，当前Buildable实例的成员变量
          ImmutableMap.copyOf(columns)); // 使用ImmutableMap.copyOf创建不可变的列映射副本，确保线程安全
    }
  }

  public static class BuildableFromExisting extends Buildable // 基于现有Update对象构建的类，继承自Buildable，实现多个接口以支持修改现有Update对象的各个参数，包括清除操作
      implements OperationBuilder.Namespace<BuildableFromExisting>,
          OperationBuilder.Table<BuildableFromExisting>,
          OperationBuilder.PartitionKey<BuildableFromExisting>,
          ClearClusteringKey<BuildableFromExisting>,
          ClearValues<BuildableFromExisting>,
          ClearCondition<BuildableFromExisting>,
          ClearNamespace<BuildableFromExisting>,
          ClearAttribute<BuildableFromExisting>,
          ClearAbacReadTagAttribute<BuildableFromExisting>,
          ClearAbacWriteTagAttribute<BuildableFromExisting> {

    BuildableFromExisting(Update update) { // 私有构造函数，接收现有的Update对象，从中提取所有参数初始化当前构建器
      super( // 调用父类Buildable的构造函数
          update.forNamespace().orElse(null), // 从Update对象获取命名空间，如果不存在则为null
          update.forTable().orElse(null), // 从Update对象获取表名，如果不存在则为null
          update.getPartitionKey()); // 从Update对象获取分区键
      this.clusteringKey = update.getClusteringKey().orElse(null); // 从Update对象获取聚簇键，如果不存在则为null
      this.columns.putAll(update.getColumns()); // 将Update对象中的所有列值添加到当前columns映射中
      this.condition = update.getCondition().orElse(null); // 从Update对象获取更新条件，如果不存在则为null
      this.attributes.putAll(update.getAttributes()); // 将Update对象中的所有属性添加到当前attributes映射中
    }

    @Override
    public BuildableFromExisting namespace(String namespaceName) { // 修改命名空间名称，返回当前BuildableFromExisting实例，参数为新的命名空间名称
      checkNotNull(namespaceName); // 校验命名空间名称不为空
      this.namespaceName = namespaceName; // 更新命名空间名称
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting table(String tableName) { // 修改表名，返回当前BuildableFromExisting实例，参数为新的表名
      checkNotNull(tableName); // 校验表名不为空
      this.tableName = tableName; // 更新表名
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting partitionKey(Key partitionKey) { // 修改分区键，返回当前BuildableFromExisting实例，参数为新的分区键
      checkNotNull(partitionKey); // 校验分区键不为空
      this.partitionKey = partitionKey; // 更新分区键
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting clusteringKey(Key clusteringKey) { // 修改聚簇键，返回当前BuildableFromExisting实例，参数为新的聚簇键
      super.clusteringKey(clusteringKey); // 调用父类的clusteringKey方法
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting attribute(String name, String value) { // 添加单个属性到attributes映射中，返回当前BuildableFromExisting实例，参数为属性名和属性值
      super.attribute(name, value); // 调用父类的attribute方法
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting attributes(Map<String, String> attributes) { // 批量添加属性到attributes映射中，返回当前BuildableFromExisting实例，参数为属性映射
      super.attributes(attributes); // 调用父类的attributes方法
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public Buildable readTag(String policyName, String readTag) { // 设置ABAC读取标签，返回当前BuildableFromExisting实例，参数为策略名称和读取标签
      super.readTag(policyName, readTag); // 调用父类的readTag方法
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public Buildable writeTag(String policyName, String writeTag) { // 设置ABAC写入标签，返回当前BuildableFromExisting实例，参数为策略名称和写入标签
      super.writeTag(policyName, writeTag); // 调用父类的writeTag方法
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting condition(MutationCondition condition) { // 修改更新条件，返回当前BuildableFromExisting实例，参数为新的条件对象
      super.condition(condition); // 调用父类的condition方法
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting booleanValue(String columnName, boolean value) { // 添加布尔类型的列值到columns映射中，返回当前BuildableFromExisting实例，参数为列名和布尔值
      super.booleanValue(columnName, value); // 调用父类的booleanValue方法
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting booleanValue(String columnName, @Nullable Boolean value) { // 添加可空布尔类型的列值到columns映射中，返回当前BuildableFromExisting实例，参数为列名和可空布尔值
      super.booleanValue(columnName, value); // 调用父类的booleanValue方法
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting intValue(String columnName, int value) { // 添加整数类型的列值到columns映射中，返回当前BuildableFromExisting实例，参数为列名和整数值
      super.intValue(columnName, value); // 调用父类的intValue方法
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting intValue(String columnName, @Nullable Integer value) { // 添加可空整数类型的列值到columns映射中，返回当前BuildableFromExisting实例，参数为列名和可空整数值
      super.intValue(columnName, value); // 调用父类的intValue方法
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting bigIntValue(String columnName, long value) { // 添加长整数类型的列值到columns映射中，返回当前BuildableFromExisting实例，参数为列名和长整数值
      super.bigIntValue(columnName, value); // 调用父类的bigIntValue方法
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting bigIntValue(String columnName, @Nullable Long value) { // 添加可空长整数类型的列值到columns映射中，返回当前BuildableFromExisting实例，参数为列名和可空长整数值
      super.bigIntValue(columnName, value); // 调用父类的bigIntValue方法
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting floatValue(String columnName, float value) { // 添加浮点数类型的列值到columns映射中，返回当前BuildableFromExisting实例，参数为列名和浮点数值
      super.floatValue(columnName, value); // 调用父类的floatValue方法
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting floatValue(String columnName, @Nullable Float value) { // 添加可空浮点数类型的列值到columns映射中，返回当前BuildableFromExisting实例，参数为列名和可空浮点数值
      super.floatValue(columnName, value); // 调用父类的floatValue方法
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting doubleValue(String columnName, double value) { // 添加双精度浮点数类型的列值到columns映射中，返回当前BuildableFromExisting实例，参数为列名和双精度浮点数值
      super.doubleValue(columnName, value); // 调用父类的doubleValue方法
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting doubleValue(String columnName, @Nullable Double value) { // 添加可空双精度浮点数类型的列值到columns映射中，返回当前BuildableFromExisting实例，参数为列名和可空双精度浮点数值
      super.doubleValue(columnName, value); // 调用父类的doubleValue方法
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting textValue(String columnName, @Nullable String value) { // 添加文本类型的列值到columns映射中，返回当前BuildableFromExisting实例，参数为列名和可空文本值
      super.textValue(columnName, value); // 调用父类的textValue方法
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting blobValue(String columnName, @Nullable byte[] value) { // 添加二进制大对象类型的列值到columns映射中，返回当前BuildableFromExisting实例，参数为列名和可空字节数组
      super.blobValue(columnName, value); // 调用父类的blobValue方法
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting blobValue(String columnName, @Nullable ByteBuffer value) { // 添加二进制大对象类型的列值到columns映射中，返回当前BuildableFromExisting实例，参数为列名和可空ByteBuffer
      super.blobValue(columnName, value); // 调用父类的blobValue方法
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting dateValue(String columnName, @Nullable LocalDate value) { // 添加日期类型的列值到columns映射中，返回当前BuildableFromExisting实例，参数为列名和可空LocalDate值
      super.dateValue(columnName, value); // 调用父类的dateValue方法
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting timeValue(String columnName, @Nullable LocalTime value) { // 添加时间类型的列值到columns映射中，返回当前BuildableFromExisting实例，参数为列名和可空LocalTime值
      super.timeValue(columnName, value); // 调用父类的timeValue方法
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting timestampValue(String columnName, @Nullable LocalDateTime value) { // 添加时间戳类型的列值到columns映射中，返回当前BuildableFromExisting实例，参数为列名和可空LocalDateTime值
      super.timestampValue(columnName, value); // 调用父类的timestampValue方法
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting timestampTZValue(String columnName, @Nullable Instant value) { // 添加带时区时间戳类型的列值到columns映射中，返回当前BuildableFromExisting实例，参数为列名和可空Instant值
      super.timestampTZValue(columnName, value); // 调用父类的timestampTZValue方法
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting value(Column<?> column) { // 添加通用类型的列值到columns映射中，返回当前BuildableFromExisting实例，参数为Column对象
      super.value(column); // 调用父类的value方法
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting clearValues() { // 清除所有列值，返回当前BuildableFromExisting实例
      columns.clear(); // 清空columns映射中的所有列值
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting clearValue(String columnName) { // 清除指定列名的列值，返回当前BuildableFromExisting实例，参数为列名
      columns.remove(columnName); // 从columns映射中移除指定列名的列值
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting clearClusteringKey() { // 清除聚簇键，返回当前BuildableFromExisting实例
      this.clusteringKey = null; // 将聚簇键设置为null
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting clearCondition() { // 清除更新条件，返回当前BuildableFromExisting实例
      this.condition = null; // 将更新条件设置为null
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting clearNamespace() { // 清除命名空间，返回当前BuildableFromExisting实例
      this.namespaceName = null; // 将命名空间名称设置为null
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting clearAttributes() { // 清除所有属性，返回当前BuildableFromExisting实例
      attributes.clear(); // 清空attributes映射中的所有属性
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting clearAttribute(String name) { // 清除指定名称的属性，返回当前BuildableFromExisting实例，参数为属性名
      attributes.remove(name); // 从attributes映射中移除指定名称的属性
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting clearReadTag(String policyName) { // 清除指定策略的ABAC读取标签，返回当前BuildableFromExisting实例，参数为策略名称
      AbacOperationAttributes.clearReadTag(attributes, policyName); // 调用AbacOperationAttributes工具类清除指定策略的读取标签
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting clearReadTags() { // 清除所有ABAC读取标签，返回当前BuildableFromExisting实例
      AbacOperationAttributes.clearReadTags(attributes); // 调用AbacOperationAttributes工具类清除所有读取标签
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting clearWriteTag(String policyName) { // 清除指定策略的ABAC写入标签，返回当前BuildableFromExisting实例，参数为策略名称
      AbacOperationAttributes.clearWriteTag(attributes, policyName); // 调用AbacOperationAttributes工具类清除指定策略的写入标签
      return this; // 返回当前实例以支持链式调用
    }

    @Override
    public BuildableFromExisting clearWriteTags() { // 清除所有ABAC写入标签，返回当前BuildableFromExisting实例
      AbacOperationAttributes.clearWriteTags(attributes); // 调用AbacOperationAttributes工具类清除所有写入标签
      return this; // 返回当前实例以支持链式调用
    }
  }
}