package com.scalar.db.api;

import static com.google.common.base.Preconditions.checkNotNull;

import com.google.common.collect.ImmutableMap;
import com.scalar.db.api.OperationBuilder.Attribute;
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

public class InsertBuilder { // Insert操作构建器，采用流式API设计模式，用于构建ScalarDB中的Insert操作对象，提供类型安全的链式调用方式

  public static class Namespace // 命名空间内部类，作为InsertBuilder的入口点，实现了命名空间和表操作的接口，用于指定操作的命名空间
      implements OperationBuilder.Namespace<Table>, OperationBuilder.Table<PartitionKey> { // 实现命名空间和表构建接口，支持指定命名空间和表名的流式操作

    Namespace() {} // 私有构造函数，只能通过InsertBuilder创建实例，确保构建流程的正确性

    @Override
    public Table namespace(String namespaceName) { // 设置命名空间名称方法，用于指定操作的命名空间
      checkNotNull(namespaceName); // 检查命名空间名称不为空，确保参数有效性
      return new Table(namespaceName); // 创建并返回Table对象，进入下一个构建阶段
    }

    @Override
    public PartitionKey table(String tableName) { // 设置表名方法，允许直接跳过命名空间设置表名
      checkNotNull(tableName); // 检查表名不为空，确保参数有效性
      return new PartitionKey(null, tableName); // 创建并返回PartitionKey对象，命名空间设为null表示使用默认命名空间
    }
  }

  public static class Table extends TableBuilder<PartitionKey> { // 表构建内部类，继承自TableBuilder，用于在指定命名空间后设置表名

    private Table(String namespaceName) { // 私有构造函数，接收已设置的命名空间名称
      super(namespaceName); // 调用父类构造函数初始化命名空间
    }

    @Override
    public PartitionKey table(String tableName) { // 设置表名方法，完成命名空间和表的设置
      checkNotNull(tableName); // 检查表名不为空，确保参数有效性
      return new PartitionKey(namespace, tableName); // 创建并返回PartitionKey对象，进入分区键构建阶段
    }
  }

  public static class PartitionKey extends PartitionKeyBuilder<Buildable> { // 分区键构建内部类，用于设置Insert操作的分区键

    private PartitionKey(@Nullable String namespaceName, String tableName) { // 私有构造函数，接收命名空间和表名
      super(namespaceName, tableName); // 调用父类构造函数初始化命名空间和表名
    }

    @Override
    public Buildable partitionKey(Key partitionKey) { // 设置分区键方法，用于指定记录的分区键
      checkNotNull(partitionKey); // 检查分区键不为空，确保参数有效性
      return new Buildable(namespaceName, tableName, partitionKey); // 创建并返回Buildable对象，进入值设置阶段
    }
  }

  public static class Buildable extends OperationBuilder.Buildable<Insert> // 可构建内部类，是InsertBuilder的核心类，实现了多个接口支持设置聚类键、值和属性
      implements ClusteringKey<Buildable>, Values<Buildable>, Attribute<Buildable> { // 实现聚类键、值和属性的构建接口，提供流式API
    final Map<String, Column<?>> columns = new LinkedHashMap<>(); // 存储所有列名和列值的映射，使用LinkedHashMap保持插入顺序，确保列的顺序性
    @Nullable Key clusteringKey; // 聚类键对象，可选字段，用于指定记录的聚类键，可为null表示不设置聚类键
    final Map<String, String> attributes = new HashMap<>(); // 存储操作属性的映射，用于设置Insert操作的附加属性，如一致性级别等

    private Buildable(@Nullable String namespace, String table, Key partitionKey) { // 私有构造函数，初始化命名空间、表名和分区键
      super(namespace, table, partitionKey); // 调用父类构造函数初始化基础信息
    }

    @Override
    public Buildable clusteringKey(Key clusteringKey) { // 设置聚类键方法，用于指定记录的聚类键
      checkNotNull(clusteringKey); // 检查聚类键不为空，确保参数有效性
      this.clusteringKey = clusteringKey; // 将聚类键存储到成员变量中
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable attribute(String name, String value) { // 设置单个属性方法，用于添加操作属性
      checkNotNull(name); // 检查属性名不为空，确保参数有效性
      checkNotNull(value); // 检查属性值不为空，确保参数有效性
      attributes.put(name, value); // 将属性名和属性值存储到attributes映射中
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable attributes(Map<String, String> attributes) { // 批量设置属性方法，用于添加多个操作属性
      checkNotNull(attributes); // 检查属性映射不为空，确保参数有效性
      this.attributes.putAll(attributes); // 将所有属性添加到attributes映射中
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable booleanValue(String columnName, boolean value) { // 设置布尔类型列值方法，用于添加布尔类型的列
      columns.put(columnName, BooleanColumn.of(columnName, value)); // 创建BooleanColumn对象并存储到columns映射中
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable booleanValue(String columnName, @Nullable Boolean value) { // 设置可空布尔类型列值方法，支持null值
      if (value != null) { // 检查值是否为null
        return booleanValue(columnName, value.booleanValue()); // 如果不为null，调用基本类型方法设置值
      }
      columns.put(columnName, BooleanColumn.ofNull(columnName)); // 如果为null，创建null值的BooleanColumn并存储
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable intValue(String columnName, int value) { // 设置整数类型列值方法，用于添加整数类型的列
      columns.put(columnName, IntColumn.of(columnName, value)); // 创建IntColumn对象并存储到columns映射中
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable intValue(String columnName, @Nullable Integer value) { // 设置可空整数类型列值方法，支持null值
      if (value != null) { // 检查值是否为null
        return intValue(columnName, value.intValue()); // 如果不为null，调用基本类型方法设置值
      }
      columns.put(columnName, IntColumn.ofNull(columnName)); // 如果为null，创建null值的IntColumn并存储
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable bigIntValue(String columnName, long value) { // 设置长整型列值方法，用于添加长整型数据类型的列
      columns.put(columnName, BigIntColumn.of(columnName, value)); // 创建BigIntColumn对象并存储到columns映射中
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable bigIntValue(String columnName, @Nullable Long value) { // 设置可空长整型列值方法，支持null值
      if (value != null) { // 检查值是否为null
        return bigIntValue(columnName, value.longValue()); // 如果不为null，调用基本类型方法设置值
      }
      columns.put(columnName, BigIntColumn.ofNull(columnName)); // 如果为null，创建null值的BigIntColumn并存储
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable floatValue(String columnName, float value) { // 设置浮点型列值方法，用于添加浮点类型数据
      columns.put(columnName, FloatColumn.of(columnName, value)); // 创建FloatColumn对象并存储到columns映射中
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable floatValue(String columnName, @Nullable Float value) { // 设置可空浮点型列值方法，支持null值
      if (value != null) { // 检查值是否为null
        return floatValue(columnName, value.floatValue()); // 如果不为null，调用基本类型方法设置值
      }
      columns.put(columnName, FloatColumn.ofNull(columnName)); // 如果为null，创建null值的FloatColumn并存储
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable doubleValue(String columnName, double value) { // 设置双精度浮点型列值方法，用于添加双精度浮点类型数据
      columns.put(columnName, DoubleColumn.of(columnName, value)); // 创建DoubleColumn对象并存储到columns映射中
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable doubleValue(String columnName, @Nullable Double value) { // 设置可空双精度浮点型列值方法，支持null值
      if (value != null) { // 检查值是否为null
        return doubleValue(columnName, value.doubleValue()); // 如果不为null，调用基本类型方法设置值
      }
      columns.put(columnName, DoubleColumn.ofNull(columnName)); // 如果为null，创建null值的DoubleColumn并存储
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable textValue(String columnName, @Nullable String value) { // 设置文本类型列值方法，用于添加字符串类型数据，支持null值
      columns.put(columnName, TextColumn.of(columnName, value)); // 创建TextColumn对象并存储到columns映射中
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable blobValue(String columnName, @Nullable byte[] value) { // 设置二进制大对象列值方法，支持字节数组形式，用于存储二进制数据
      columns.put(columnName, BlobColumn.of(columnName, value)); // 创建BlobColumn对象并存储到columns映射中
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable blobValue(String columnName, @Nullable ByteBuffer value) { // 设置二进制大对象列值方法，支持ByteBuffer形式，用于存储二进制数据
      columns.put(columnName, BlobColumn.of(columnName, value)); // 创建BlobColumn对象并存储到columns映射中
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable dateValue(String columnName, @Nullable LocalDate value) { // 设置日期类型列值方法，用于添加日期类型数据，支持null值
      columns.put(columnName, DateColumn.of(columnName, value)); // 创建DateColumn对象并存储到columns映射中
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable timeValue(String columnName, @Nullable LocalTime value) { // 设置时间类型列值方法，用于添加时间类型数据，支持null值
      columns.put(columnName, TimeColumn.of(columnName, value)); // 创建TimeColumn对象并存储到columns映射中
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable timestampValue(String columnName, @Nullable LocalDateTime value) { // 设置时间戳类型列值方法，用于添加本地日期时间数据，支持null值
      columns.put(columnName, TimestampColumn.of(columnName, value)); // 创建TimestampColumn对象并存储到columns映射中
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable timestampTZValue(String columnName, @Nullable Instant value) { // 设置带时区的时间戳类型列值方法，用于添加带时区的日期时间数据，支持null值
      columns.put(columnName, TimestampTZColumn.of(columnName, value)); // 创建TimestampTZColumn对象并存储到columns映射中
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Buildable value(Column<?> column) { // 设置通用列值方法，接受任意类型的Column对象，提供最大的灵活性
      columns.put(column.getName(), column); // 将列对象以其名称为键存储到columns映射中
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public Insert build() { // 构建Insert对象方法，完成构建流程并返回最终的Insert操作对象
      return new Insert( // 创建Insert对象实例
          namespaceName, // 传入命名空间名称
          tableName, // 传入表名
          partitionKey, // 传入分区键
          clusteringKey, // 传入聚类键
          ImmutableMap.copyOf(attributes), // 创建属性的不可变副本，确保Insert对象的不可变性
          ImmutableMap.copyOf(columns)); // 创建列的不可变副本，确保Insert对象的不可变性
    }
  }

  public static class BuildableFromExisting extends Buildable // 基于现有Insert对象构建的内部类，继承自Buildable，用于修改已有的Insert操作
      implements OperationBuilder.Namespace<BuildableFromExisting>, // 实现命名空间接口，支持修改命名空间
          OperationBuilder.Table<BuildableFromExisting>, // 实现表接口，支持修改表名
          OperationBuilder.PartitionKey<BuildableFromExisting>, // 实现分区键接口，支持修改分区键
          ClearClusteringKey<BuildableFromExisting>, // 实现清除聚类键接口，支持清除聚类键
          ClearValues<BuildableFromExisting>, // 实现清除值接口，支持清除列值
          ClearNamespace<BuildableFromExisting>, // 实现清除命名空间接口，支持清除命名空间
          ClearAttribute<BuildableFromExisting> { // 实现清除属性接口，支持清除属性

    BuildableFromExisting(Insert insert) { // 构造函数，从现有的Insert对象初始化构建器
      super( // 调用父类构造函数
          insert.forNamespace().orElse(null), // 获取Insert对象的命名空间，如果不存在则为null
          insert.forTable().orElse(null), // 获取Insert对象的表名，如果不存在则为null
          insert.getPartitionKey()); // 获取Insert对象的分区键
      this.clusteringKey = insert.getClusteringKey().orElse(null); // 获取Insert对象的聚类键，如果不存在则为null
      this.columns.putAll(insert.getColumns()); // 将Insert对象的所有列复制到构建器中
      this.attributes.putAll(insert.getAttributes()); // 将Insert对象的所有属性复制到构建器中
    }

    @Override
    public BuildableFromExisting namespace(String namespaceName) { // 修改命名空间方法，用于更改Insert操作的命名空间
      checkNotNull(namespaceName); // 检查命名空间名称不为空，确保参数有效性
      this.namespaceName = namespaceName; // 更新命名空间名称
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting table(String tableName) { // 修改表名方法，用于更改Insert操作的表名
      checkNotNull(tableName); // 检查表名不为空，确保参数有效性
      this.tableName = tableName; // 更新表名
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting partitionKey(Key partitionKey) { // 修改分区键方法，用于更改Insert操作的分区键
      checkNotNull(partitionKey); // 检查分区键不为空，确保参数有效性
      this.partitionKey = partitionKey; // 更新分区键
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting clusteringKey(Key clusteringKey) { // 修改聚类键方法，用于更改Insert操作的聚类键
      super.clusteringKey(clusteringKey); // 调用父类方法设置聚类键
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting attribute(String name, String value) { // 添加单个属性方法，用于添加或修改Insert操作的属性
      super.attribute(name, value); // 调用父类方法添加属性
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting attributes(Map<String, String> attributes) { // 批量添加属性方法，用于添加或修改Insert操作的多个属性
      super.attributes(attributes); // 调用父类方法批量添加属性
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting booleanValue(String columnName, boolean value) { // 设置布尔类型列值方法，用于添加或修改布尔类型的列
      super.booleanValue(columnName, value); // 调用父类方法设置布尔值
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting booleanValue(String columnName, @Nullable Boolean value) { // 设置可空布尔类型列值方法，用于添加或修改布尔类型的列，支持null值
      super.booleanValue(columnName, value); // 调用父类方法设置布尔值
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting intValue(String columnName, int value) { // 设置整数类型列值方法，用于添加或修改整数类型的列
      super.intValue(columnName, value); // 调用父类方法设置整数值
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting intValue(String columnName, @Nullable Integer value) { // 设置可空整数类型列值方法，用于添加或修改整数类型的列，支持null值
      super.intValue(columnName, value); // 调用父类方法设置整数值
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting bigIntValue(String columnName, long value) { // 设置长整型列值方法，用于添加或修改长整型数据类型的列
      super.bigIntValue(columnName, value); // 调用父类方法设置长整数值
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting bigIntValue(String columnName, @Nullable Long value) { // 设置可空长整型列值方法，用于添加或修改长整型数据类型的列，支持null值
      super.bigIntValue(columnName, value); // 调用父类方法设置长整数值
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting floatValue(String columnName, float value) { // 设置浮点型列值方法，用于添加或修改浮点类型数据
      super.floatValue(columnName, value); // 调用父类方法设置浮点值
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting floatValue(String columnName, @Nullable Float value) { // 设置可空浮点型列值方法，用于添加或修改浮点类型数据，支持null值
      super.floatValue(columnName, value); // 调用父类方法设置浮点值
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting doubleValue(String columnName, double value) { // 设置双精度浮点型列值方法，用于添加或修改双精度浮点类型数据
      super.doubleValue(columnName, value); // 调用父类方法设置双精度浮点值
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting doubleValue(String columnName, @Nullable Double value) { // 设置可空双精度浮点型列值方法，用于添加或修改双精度浮点类型数据，支持null值
      super.doubleValue(columnName, value); // 调用父类方法设置双精度浮点值
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting textValue(String columnName, @Nullable String value) { // 设置文本类型列值方法，用于添加或修改字符串类型数据，支持null值
      super.textValue(columnName, value); // 调用父类方法设置文本值
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting blobValue(String columnName, @Nullable byte[] value) { // 设置二进制大对象列值方法，用于添加或修改二进制数据，支持字节数组形式
      super.blobValue(columnName, value); // 调用父类方法设置二进制数据
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting blobValue(String columnName, @Nullable ByteBuffer value) { // 设置二进制大对象列值方法，用于添加或修改二进制数据，支持ByteBuffer形式
      super.blobValue(columnName, value); // 调用父类方法设置二进制数据
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting dateValue(String columnName, @Nullable LocalDate value) { // 设置日期类型列值方法，用于添加或修改日期类型数据，支持null值
      super.dateValue(columnName, value); // 调用父类方法设置日期值
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting timeValue(String columnName, @Nullable LocalTime value) { // 设置时间类型列值方法，用于添加或修改时间类型数据，支持null值
      super.timeValue(columnName, value); // 调用父类方法设置时间值
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting timestampValue(String columnName, @Nullable LocalDateTime value) { // 设置时间戳类型列值方法，用于添加或修改本地日期时间数据，支持null值
      super.timestampValue(columnName, value); // 调用父类方法设置时间戳值
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting timestampTZValue(String columnName, @Nullable Instant value) { // 设置带时区的时间戳类型列值方法，用于添加或修改带时区的日期时间数据，支持null值
      super.timestampTZValue(columnName, value); // 调用父类方法设置带时区的时间戳值
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting value(Column<?> column) { // 设置通用列值方法，用于添加或修改任意类型的列
      super.value(column); // 调用父类方法设置列值
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting clearValues() { // 清除所有列值方法，用于删除Insert操作的所有列数据
      columns.clear(); // 清空columns映射，删除所有列
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting clearValue(String columnName) { // 清除指定列值方法，用于删除Insert操作的指定列数据
      columns.remove(columnName); // 从columns映射中移除指定的列
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting clearClusteringKey() { // 清除聚类键方法，用于删除Insert操作的聚类键
      this.clusteringKey = null; // 将聚类键设置为null
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting clearNamespace() { // 清除命名空间方法，用于删除Insert操作的命名空间
      this.namespaceName = null; // 将命名空间名称设置为null
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting clearAttributes() { // 清除所有属性方法，用于删除Insert操作的所有属性
      attributes.clear(); // 清空attributes映射，删除所有属性
      return this; // 返回当前对象，支持链式调用
    }

    @Override
    public BuildableFromExisting clearAttribute(String name) { // 清除指定属性方法，用于删除Insert操作的指定属性
      attributes.remove(name); // 从attributes映射中移除指定的属性
      return this; // 返回当前对象，支持链式调用
    }
  }
}
