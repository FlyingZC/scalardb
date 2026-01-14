package com.scalar.db.api;

import static com.google.common.base.Preconditions.checkNotNull;

import com.google.common.base.MoreObjects;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.scalar.db.api.PutBuilder.BuildableFromExisting;
import com.scalar.db.api.PutBuilder.Namespace;
import com.scalar.db.common.CoreError;
import com.scalar.db.io.BigIntColumn;
import com.scalar.db.io.BlobColumn;
import com.scalar.db.io.BooleanColumn;
import com.scalar.db.io.Column;
import com.scalar.db.io.DataType;
import com.scalar.db.io.DoubleColumn;
import com.scalar.db.io.FloatColumn;
import com.scalar.db.io.IntColumn;
import com.scalar.db.io.Key;
import com.scalar.db.io.TextColumn;
import com.scalar.db.io.Value;
import com.scalar.db.transaction.consensuscommit.ConsensusCommitOperationAttributes;
import com.scalar.db.util.ScalarDbUtils;
import java.nio.ByteBuffer;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.concurrent.NotThreadSafe;

/**
 * A command to put an entry in the underlying storage.
 *
 * @author Hiroyuki Yamada
 */
@NotThreadSafe
public class Put extends Mutation { // 表示向底层存储插入数据的命令，继承自Mutation类，用于表示插入操作

  private final Map<String, Column<?>> columns; // 存储要插入的列数据，键为列名，值为Column对象，使用final确保不可变引用

  Put( // 构造Put对象，由内部Builder调用，用于创建完整的Put操作实例
      @Nullable String namespace, // 命名空间，可为空，用于逻辑隔离
      String tableName, // 表名，指定要操作的数据表
      Key partitionKey, // 分区键，用于确定数据在存储中的分区位置
      @Nullable Key clusteringKey, // 聚簇键，可为空，用于在分区内排序数据
      @Nullable Consistency consistency, // 一致性级别，可为空，指定读写的强/弱一致性
      ImmutableMap<String, String> attributes, // 操作属性，不可变Map，包含额外的元数据信息
      @Nullable MutationCondition condition, // 条件，可为空，用于条件更新
      Map<String, Column<?>> columns) { // 要插入的列数据Map
    super(namespace, tableName, partitionKey, clusteringKey, consistency, attributes, condition); // 调用父类Mutation的构造函数初始化基础属性
    this.columns = columns; // 保存列数据到成员变量
  }

  /**
   * Constructs a {@code Put} with the specified partition {@link Key}.
   *
   * @param partitionKey a partition {@code Key} (it might be composed of multiple values)
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link Put#newBuilder()}
   *     instead
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public Put(Key partitionKey) { // 使用分区键构造Put对象，已废弃，建议使用Builder模式
    this(partitionKey, null); // 调用双参数构造函数，聚簇键设为null
  }

  /**
   * Constructs a {@code Put} with the specified partition {@link Key} and the clustering {@link
   * Key}.
   *
   * @param partitionKey a partition {@code Key} (it might be composed of multiple values)
   * @param clusteringKey a clustering {@code Key} (it might be composed of multiple values)
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link Put#newBuilder()}
   *     instead
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public Put(Key partitionKey, Key clusteringKey) { // 使用分区键和聚簇键构造Put对象，已废弃
    super(partitionKey, clusteringKey); // 调用父类Mutation的构造函数初始化键
    columns = new LinkedHashMap<>(); // 初始化空的LinkedHashMap用于存储列数据，保持插入顺序
  }

  /**
   * Copy a Put.
   *
   * @param put a Put
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link
   *     Put#newBuilder(Put)} instead
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public Put(Put put) { // 复制构造函数，基于现有Put对象创建新实例，已废弃
    super(put); // 调用父类Mutation的复制构造函数
    columns = new LinkedHashMap<>(put.columns); // 深度复制列数据Map
  }

  /**
   * Build a {@code Put} operation using a builder.
   *
   * @return a {@code Put} operation builder
   */
  public static Namespace newBuilder() { // 创建新的Put操作Builder，采用Builder模式构建复杂对象
    return new Namespace(); // 返回Namespace阶段的Builder实例
  }

  /**
   * Build a {@code Put} operation from an existing {@code Put} object using a builder. The builder
   * will be parametrized by default with all the existing {@code Put} parameters.
   *
   * @param put an existing {@code Put} operation
   * @return a {@code Put} operation builder
   */
  public static BuildableFromExisting newBuilder(Put put) { // 基于现有Put对象创建Builder，预填充所有参数
    checkNotNull(put); // 检查Put对象不为null
    return new BuildableFromExisting(put); // 返回BuildableFromExisting阶段的Builder实例
  }

  /**
   * Adds the specified {@link Value} to the list of put values.
   *
   * @param value a {@code Value} to put
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Put builder instead; to create a Put builder, use {@link Put#newBuilder()}
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public Put withValue(Value<?> value) { // 添加Value对象到Put操作，已废弃
    return withValue(ScalarDbUtils.toColumn(value)); // 将Value转换为Column后添加
  }

  /**
   * Adds the specified BOOLEAN value to the list of put values.
   *
   * @param columnName a column name of the value
   * @param booleanValue a BOOLEAN value to put
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Put builder instead; to create a Put builder, use {@link Put#newBuilder()}
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public Put withValue(String columnName, boolean booleanValue) { // 添加boolean值到Put操作，已废弃
    return withBooleanValue(columnName, booleanValue); // 委托给withBooleanValue方法
  }

  /**
   * Adds the specified BOOLEAN value to the list of put values.
   *
   * @param columnName a column name of the value
   * @param value a BOOLEAN value to put
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Put builder instead; to create a Put builder, use {@link Put#newBuilder()}
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public Put withBooleanValue(String columnName, boolean value) { // 添加boolean类型的列值，已废弃
    columns.put(columnName, BooleanColumn.of(columnName, value)); // 创建BooleanColumn并添加到columns Map
    return this; // 返回this以支持链式调用
  }

  /**
   * Adds the specified BOOLEAN value to the list of put values.
   *
   * @param columnName a column name of the value
   * @param value a BOOLEAN value to put
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Put builder instead; to create a Put builder, use {@link Put#newBuilder()}
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public Put withBooleanValue(String columnName, @Nullable Boolean value) { // 添加可空的Boolean类型列值，已废弃
    if (value != null) { // 如果值不为null
      return withBooleanValue(columnName, value.booleanValue()); // 调用基本类型版本
    }
    columns.put(columnName, BooleanColumn.ofNull(columnName)); // 创建null值的BooleanColumn
    return this; // 返回this以支持链式调用
  }

  /**
   * Adds the specified INT value to the list of put values.
   *
   * @param columnName a column name of the value
   * @param intValue a INT value to put
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Put builder instead; to create a Put builder, use {@link Put#newBuilder()}
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public Put withValue(String columnName, int intValue) { // 添加int值到Put操作，已废弃
    return withIntValue(columnName, intValue); // 委托给withIntValue方法
  }

  /**
   * Adds the specified INT value to the list of put values.
   *
   * @param columnName a column name of the value
   * @param value a INT value to put
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Put builder instead; to create a Put builder, use {@link Put#newBuilder()}
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public Put withIntValue(String columnName, int value) { // 添加int类型的列值，已废弃
    columns.put(columnName, IntColumn.of(columnName, value)); // 创建IntColumn并添加到columns Map
    return this; // 返回this以支持链式调用
  }

  /**
   * Adds the specified INT value to the list of put values.
   *
   * @param columnName a column name of the value
   * @param value a INT value to put
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Put builder instead; to create a Put builder, use {@link Put#newBuilder()}
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public Put withIntValue(String columnName, @Nullable Integer value) { // 添加可空的Integer类型列值，已废弃
    if (value != null) { // 如果值不为null
      return withIntValue(columnName, value.intValue()); // 调用基本类型版本
    }
    columns.put(columnName, IntColumn.ofNull(columnName)); // 创建null值的IntColumn
    return this; // 返回this以支持链式调用
  }

  /**
   * Adds the specified BIGINT value to the list of put values.
   *
   * @param columnName a column name of the value
   * @param bigIntValue a BIGINT value to put
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Put builder instead; to create a Put builder, use {@link Put#newBuilder()}
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public Put withValue(String columnName, long bigIntValue) { // 添加long值到Put操作，已废弃
    return withBigIntValue(columnName, bigIntValue); // 委托给withBigIntValue方法
  }

  /**
   * Adds the specified BIGINT value to the list of put values.
   *
   * @param columnName a column name of the value
   * @param value a BIGINT value to put
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Put builder instead; to create a Put builder, use {@link Put#newBuilder()}
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public Put withBigIntValue(String columnName, long value) { // 添加long类型的列值，已废弃
    columns.put(columnName, BigIntColumn.of(columnName, value)); // 创建BigIntColumn并添加到columns Map
    return this; // 返回this以支持链式调用
  }

  /**
   * Adds the specified BIGINT value to the list of put values.
   *
   * @param columnName a column name of the value
   * @param value a BIGINT value to put
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Put builder instead; to create a Put builder, use {@link Put#newBuilder()}
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public Put withBigIntValue(String columnName, @Nullable Long value) { // 添加可空的Long类型列值，已废弃
    if (value != null) { // 如果值不为null
      return withBigIntValue(columnName, value.longValue()); // 调用基本类型版本
    }
    columns.put(columnName, BigIntColumn.ofNull(columnName)); // 创建null值的BigIntColumn
    return this; // 返回this以支持链式调用
  }

  /**
   * Adds the specified FLOAT value to the list of put values.
   *
   * @param columnName a column name of the value
   * @param floatValue a value to put
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Put builder instead; to create a Put builder, use {@link Put#newBuilder()}
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public Put withValue(String columnName, float floatValue) { // 添加float值到Put操作，已废弃
    return withFloatValue(columnName, floatValue); // 委托给withFloatValue方法
  }

  /**
   * Adds the specified FLOAT value to the list of put values.
   *
   * @param columnName a column name of the value
   * @param value a FLOAT value to put
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Put builder instead; to create a Put builder, use {@link Put#newBuilder()}
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public Put withFloatValue(String columnName, float value) { // 添加float类型的列值，已废弃
    columns.put(columnName, FloatColumn.of(columnName, value)); // 创建FloatColumn并添加到columns Map
    return this; // 返回this以支持链式调用
  }

  /**
   * Adds the specified FLOAT value to the list of put values.
   *
   * @param columnName a column name of the value
   * @param value a FLOAT value to put
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Put builder instead; to create a Put builder, use {@link Put#newBuilder()}
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public Put withFloatValue(String columnName, @Nullable Float value) { // 添加可空的Float类型列值，已废弃
    if (value != null) { // 如果值不为null
      return withFloatValue(columnName, value.floatValue()); // 调用基本类型版本
    }
    columns.put(columnName, FloatColumn.ofNull(columnName)); // 创建null值的FloatColumn
    return this; // 返回this以支持链式调用
  }

  /**
   * Adds the specified DOUBLE value to the list of put values.
   *
   * @param columnName a column name of the value
   * @param doubleValue a DOUBLE value to put
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Put builder instead; to create a Put builder, use {@link Put#newBuilder()}
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public Put withValue(String columnName, double doubleValue) { // 添加double值到Put操作，已废弃
    return withDoubleValue(columnName, doubleValue); // 委托给withDoubleValue方法
  }

  /**
   * Adds the specified DOUBLE value to the list of put values.
   *
   * @param columnName a column name of the value
   * @param value a DOUBLE value to put
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Put builder instead; to create a Put builder, use {@link Put#newBuilder()}
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public Put withDoubleValue(String columnName, double value) { // 添加double类型的列值，已废弃
    columns.put(columnName, DoubleColumn.of(columnName, value)); // 创建DoubleColumn并添加到columns Map
    return this; // 返回this以支持链式调用
  }

  /**
   * Adds the specified DOUBLE value to the list of put values.
   *
   * @param columnName a column name of the value
   * @param value a DOUBLE value to put
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Put builder instead; to create a Put builder, use {@link Put#newBuilder()}
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public Put withDoubleValue(String columnName, @Nullable Double value) { // 添加可空的Double类型列值，已废弃
    if (value != null) { // 如果值不为null
      return withDoubleValue(columnName, value.doubleValue()); // 调用基本类型版本
    }
    columns.put(columnName, DoubleColumn.ofNull(columnName)); // 创建null值的DoubleColumn
    return this; // 返回this以支持链式调用
  }

  /**
   * Adds the specified TEXT value to the list of put values.
   *
   * @param columnName a column name of the value
   * @param textValue a TEXT value to put
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Put builder instead; to create a Put builder, use {@link Put#newBuilder()}
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public Put withValue(String columnName, @Nullable String textValue) { // 添加String值到Put操作，已废弃
    return withTextValue(columnName, textValue); // 委托给withTextValue方法
  }

  /**
   * Adds the specified TEXT value to the list of put values.
   *
   * @param columnName a column name of the value
   * @param value a TEXT value to put
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Put builder instead; to create a Put builder, use {@link Put#newBuilder()}
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public Put withTextValue(String columnName, @Nullable String value) { // 添加String类型的列值，已废弃
    columns.put(columnName, TextColumn.of(columnName, value)); // 创建TextColumn并添加到columns Map
    return this; // 返回this以支持链式调用
  }

  /**
   * Adds the specified BLOB value as a byte array to the list of put values.
   *
   * @param columnName a column name of the value
   * @param blobValue a BLOB value to put
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Put builder instead; to create a Put builder, use {@link Put#newBuilder()}
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public Put withValue(String columnName, @Nullable byte[] blobValue) { // 添加byte数组到Put操作，已废弃
    return withBlobValue(columnName, blobValue); // 委托给withBlobValue方法
  }

  /**
   * Adds the specified BLOB value as a byte array to the list of put values.
   *
   * @param columnName a column name of the value
   * @param value a BLOB value to put
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Put builder instead; to create a Put builder, use {@link Put#newBuilder()}
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public Put withBlobValue(String columnName, @Nullable byte[] value) { // 添加byte数组类型的列值，已废弃
    columns.put(columnName, BlobColumn.of(columnName, value)); // 创建BlobColumn并添加到columns Map
    return this; // 返回this以支持链式调用
  }

  /**
   * Adds the specified Blob value as a ByteBuffer to the list of put values.
   *
   * @param columnName a column name of the value
   * @param blobValue a BLOB value to put
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Put builder instead; to create a Put builder, use {@link Put#newBuilder()}
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public Put withValue(String columnName, @Nullable ByteBuffer blobValue) { // 添加ByteBuffer到Put操作，已废弃
    return withBlobValue(columnName, blobValue); // 委托给withBlobValue方法
  }

  /**
   * Adds the specified Blob value as a ByteBuffer to the list of put values.
   *
   * @param columnName a column name of the value
   * @param value a BLOB value to put
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Put builder instead; to create a Put builder, use {@link Put#newBuilder()}
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public Put withBlobValue(String columnName, @Nullable ByteBuffer value) { // 添加ByteBuffer类型的列值，已废弃
    columns.put(columnName, BlobColumn.of(columnName, value)); // 创建BlobColumn并添加到columns Map
    return this; // 返回this以支持链式调用
  }

  /**
   * Adds the specified collection of {@link Value}s to the list of put values.
   *
   * @param values a collection of {@code Value}s to put
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
   */
  @Deprecated
  public Put withValues(Collection<Value<?>> values) { // 批量添加Value集合到Put操作，已废弃
    values.forEach(v -> this.columns.put(v.getName(), ScalarDbUtils.toColumn(v))); // 遍历集合，将每个Value转换为Column添加到Map
    return this; // 返回this以支持链式调用
  }

  /**
   * Adds a column to the list of put values.
   *
   * <p>This method is primarily for internal use. Breaking changes can and will be introduced to
   * this method. Users should not depend on it.
   *
   * @param column a column to put
   * @return this object
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Put builder instead; to create a Put builder, use {@link Put#newBuilder()}
   */
  @Deprecated
  public Put withValue(Column<?> column) { // 添加Column对象到Put操作，主要用于内部使用，已废弃
    columns.put(column.getName(), column); // 直接将Column添加到columns Map
    return this; // 返回this以支持链式调用
  }

  /**
   * Returns a map of {@link Value}s.
   *
   * @return a map of {@code Value}s
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
   */
  @Deprecated
  public Map<String, Value<?>> getValues() { // 获取所有列值作为Value对象的Map，已废弃
    Map<String, Value<?>> ret = new HashMap<>(); // 创建返回用的HashMap
    columns.forEach( // 遍历所有列
        (k, c) -> {
          Value<?> value; // 声明Value变量
          if (c.hasNullValue() // 如果列值为null
              && c.getDataType() != DataType.TEXT // 且不是TEXT类型
              && c.getDataType() != DataType.BLOB) { // 且不是BLOB类型
            value = null; // 设置为null
          } else { // 否则
            value = ScalarDbUtils.toValue(c); // 将Column转换为Value
          }
          ret.put(k, value); // 将键值对添加到返回Map
        });
    return ret; // 返回Value的Map
  }

  /**
   * Returns a map of {@link Column}s.
   *
   * <p>This method is primarily for internal use. Breaking changes can and will be introduced to
   * this method. Users should not depend on it.
   *
   * @return a map of {@code Column}s
   */
  public Map<String, Column<?>> getColumns() { // 获取所有列作为Column对象的不可变Map，主要用于内部使用
    return ImmutableMap.copyOf(columns); // 返回columns的不可变副本
  }

  /**
   * Indicates whether the value of the specified column added to the list of put values is NULL.
   *
   * @param columnName a column name of the value
   * @return whether the value of the specified column is NULL
   */
  public boolean isNullValue(String columnName) { // 判断指定列的值是否为NULL
    checkIfExists(columnName); // 检查列是否存在
    return columns.get(columnName).hasNullValue(); // 返回列是否包含null值
  }

  /**
   * Returns the BOOLEAN value of the specified column added to the list of put values.
   *
   * <p>Note that, due to its signature, this method cannot return null. If the value is NULL, it
   * will return 0. If this doesn't work for you, either call {@link #isNullValue(String)} before
   * calling this method, or use {@link #getValueAsObject(String)} instead.
   *
   * @param columnName a column name of the value
   * @return the BOOLEAN value of the specified column
   */
  public boolean getBooleanValue(String columnName) { // 获取指定列的boolean值
    checkIfExists(columnName); // 检查列是否存在
    return columns.get(columnName).getBooleanValue(); // 返回boolean值，null时返回false
  }

  /**
   * Returns the INT value of the specified column added to the list of put values.
   *
   * <p>Note that, due to its signature, this method cannot return null. If the value is NULL, it
   * will return 0. If this doesn't work for you, either call {@link #isNullValue(String)} before
   * calling this method, or use {@link #getValueAsObject(String)} instead.
   *
   * @param columnName a column name of the value
   * @return the INT value of the specified column
   */
  public int getIntValue(String columnName) { // 获取指定列的int值
    checkIfExists(columnName); // 检查列是否存在
    return columns.get(columnName).getIntValue(); // 返回int值，null时返回0
  }

  /**
   * Returns the BIGINT value of the specified column added to the list of put values.
   *
   * <p>Note that, due to its signature, this method cannot return null. If the value is NULL, it
   * will return 0. If this doesn't work for you, either call {@link #isNullValue(String)} before
   * calling this method, or use {@link #getValueAsObject(String)} instead.
   *
   * @param columnName a column name of the value
   * @return the BIGINT value of the specified column
   */
  public long getBigIntValue(String columnName) { // 获取指定列的long值
    checkIfExists(columnName); // 检查列是否存在
    return columns.get(columnName).getBigIntValue(); // 返回long值，null时返回0
  }

  /**
   * Returns the FLOAT value of the specified column added to the list of put values.
   *
   * <p>Note that, due to its signature, this method cannot return null. If the value is NULL, it
   * will return 0.0. If this doesn't work for you, either call {@link #isNullValue(String)} before
   * calling this method, or use {@link #getValueAsObject(String)} instead.
   *
   * @param columnName a column name of the value
   * @return the FLOAT value of the specified column
   */
  public float getFloatValue(String columnName) { // 获取指定列的float值
    checkIfExists(columnName); // 检查列是否存在
    return columns.get(columnName).getFloatValue(); // 返回float值，null时返回0.0
  }

  /**
   * Returns the DOUBLE value of the specified column added to the list of put values.
   *
   * <p>Note that, due to its signature, this method cannot return null. If the value is NULL, it
   * will return 0.0. If this doesn't work for you, either call {@link #isNullValue(String)} before
   * calling this method, or use {@link #getValueAsObject(String)} instead.
   *
   * @param columnName a column name of the value
   * @return the DOUBLE value of the specified column
   */
  public double getDoubleValue(String columnName) { // 获取指定列的double值
    checkIfExists(columnName); // 检查列是否存在
    return columns.get(columnName).getDoubleValue(); // 返回double值，null时返回0.0
  }

  /**
   * Returns the TEXT value of the specified column added to the list of put values.
   *
   * @param columnName a column name of the value
   * @return the TEXT value of the specified column. If the value is NULL, null
   */
  @Nullable
  public String getTextValue(String columnName) { // 获取指定列的String值
    checkIfExists(columnName); // 检查列是否存在
    return columns.get(columnName).getTextValue(); // 返回String值，可为null
  }

  /**
   * Returns the BLOB value of the specified column added to the list of put values as a ByteBuffer
   * type.
   *
   * @param columnName a column name of the value
   * @return the BLOB value of the specified column. If the value is NULL, null
   */
  @Nullable
  public ByteBuffer getBlobValue(String columnName) { // 获取指定列的ByteBuffer值
    return getBlobValueAsByteBuffer(columnName); // 委托给getBlobValueAsByteBuffer方法
  }

  /**
   * Returns the BLOB value of the specified column added to the list of put values as a ByteBuffer
   * type.
   *
   * @param columnName a column name of the value
   * @return the BLOB value of the specified column. If the value is NULL, null
   */
  @Nullable
  public ByteBuffer getBlobValueAsByteBuffer(String columnName) { // 获取指定列的ByteBuffer值
    checkIfExists(columnName); // 检查列是否存在
    return columns.get(columnName).getBlobValueAsByteBuffer(); // 返回ByteBuffer值，可为null
  }

  /**
   * Returns the BLOB value of the specified column added to the list of put values as a byte array
   * type.
   *
   * @param columnName a column name of the value
   * @return the BLOB value of the specified column. If the value is NULL, null
   */
  @Nullable
  public byte[] getBlobValueAsBytes(String columnName) { // 获取指定列的byte数组值
    checkIfExists(columnName); // 检查列是否存在
    return columns.get(columnName).getBlobValueAsBytes(); // 返回byte数组值，可为null
  }

  /**
   * Returns the DATE value of the specified column added to the list of put values as a LocalDate
   * type.
   *
   * @param columnName a column name of the value
   * @return the DATE value of the specified column. If the value is NULL, null
   */
  @Nullable
  public LocalDate getDateValue(String columnName) { // 获取指定列的LocalDate值
    checkIfExists(columnName); // 检查列是否存在
    return columns.get(columnName).getDateValue(); // 返回LocalDate值，可为null
  }

  /**
   * Returns the TIME value of the specified column added to the list of put values as a LocalTime
   * type.
   *
   * @param columnName a column name of the value
   * @return the TIME value of the specified column. If the value is NULL, null
   */
  @Nullable
  public LocalTime getTimeValue(String columnName) { // 获取指定列的LocalTime值
    checkIfExists(columnName); // 检查列是否存在
    return columns.get(columnName).getTimeValue(); // 返回LocalTime值，可为null
  }

  /**
   * Returns the TIMESTAMP value of the specified column added to the list of put values as a
   * LocalDateTime type.
   *
   * @param columnName a column name of the value
   * @return the TIMESTAMP value of the specified column. If the value is NULL, null
   */
  @Nullable
  public LocalDateTime getTimestampValue(String columnName) { // 获取指定列的LocalDateTime值
    checkIfExists(columnName); // 检查列是否存在
    return columns.get(columnName).getTimestampValue(); // 返回LocalDateTime值，可为null
  }

  /**
   * Returns the TIMESTAMPTZ value of the specified column added to the list of put values as an
   * Instant type.
   *
   * @param columnName a column name of the value
   * @return the TIMESTAMPTZ value of the specified column. If the value is NULL, null
   */
  @Nullable
  public Instant getTimestampTZValue(String columnName) { // 获取指定列的Instant值（带时区时间戳）
    checkIfExists(columnName); // 检查列是否存在
    return columns.get(columnName).getTimestampTZValue(); // 返回Instant值，可为null
  }

  /**
   * Returns the value of the specified column added to the list of put values as an Object type.
   *
   * <p>If the columns is a BOOLEAN type, it returns a {@code Boolean} object. If the columns is an
   * INT type, it returns an {@code Integer} object. If the columns is a BIGINT type, it returns a
   * {@code LONG} object. If the columns is a FLOAT type, it returns a {@code FLOAT} object. If the
   * columns is a DOUBLE type, it returns a {@code DOUBLE} object. If the columns is a TEXT type, it
   * returns a {@code String} object. If the columns is a BLOB type, it returns a {@code ByteBuffer}
   * object.
   *
   * @param columnName a column name of the value
   * @return the value of the specified column. If the value is NULL, null
   */
  @Nullable
  public Object getValueAsObject(String columnName) { // 获取指定列的Object类型值
    checkIfExists(columnName); // 检查列是否存在
    return columns.get(columnName).getValueAsObject(); // 返回Object值，可为null
  }

  /**
   * Indicates whether the list of put values contains the specified column.
   *
   * @param columnName a column name of the value
   * @return whether the result contains the specified column name
   */
  public boolean containsColumn(String columnName) { // 判断Put操作是否包含指定列
    return columns.containsKey(columnName); // 检查columns Map中是否包含该列名
  }

  /**
   * Returns a set of the contained column names for the values added to the list of put values.
   *
   * @return a set of the contained column names
   */
  public Set<String> getContainedColumnNames() { // 获取Put操作中包含的所有列名集合
    return ImmutableSet.copyOf(columns.keySet()); // 返回列名的不可变Set副本
  }

  private void checkIfExists(String name) { // 私有方法：检查列是否存在
    if (!containsColumn(name)) { // 如果列不存在
      throw new IllegalArgumentException(CoreError.COLUMN_NOT_FOUND.buildMessage(name)); // 抛出非法参数异常
    }
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Put builder instead; to create a Put builder, use {@link Put#newBuilder()}
   */
  @Deprecated
  @Override
  public Put forNamespace(String namespace) { // 设置命名空间，已废弃
    return (Put) super.forNamespace(namespace); // 调用父类方法并返回Put类型
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Put builder instead; to create a Put builder, use {@link Put#newBuilder()}
   */
  @Deprecated
  @Override
  public Put forTable(String tableName) { // 设置表名，已废弃
    return (Put) super.forTable(tableName); // 调用父类方法并返回Put类型
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Put builder instead; to create a Put builder, use {@link Put#newBuilder()}
   */
  @Deprecated
  @Override
  public Put withConsistency(Consistency consistency) { // 设置一致性级别，已废弃
    return (Put) super.withConsistency(consistency); // 调用父类方法并返回Put类型
  }

  /**
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use the setter method of the
   *     Put builder instead; to create a Put builder, use {@link Put#newBuilder()}
   */
  @Override
  @Deprecated
  public Put withCondition(MutationCondition condition) { // 设置条件，已废弃
    return (Put) super.withCondition(condition); // 调用父类方法并返回Put类型
  }

  @Nonnull
  @Override
  public Optional<MutationCondition> getCondition() { // 获取条件，返回Optional包装
    return super.getCondition(); // 调用父类方法
  }

  /**
   * Returns whether implicit pre-read is enabled for this Put. This is a utility method for
   * Consensus Commit.
   *
   * @return whether implicit pre-read is enabled for this Put
   * @deprecated As of release 3.15.0. Will be removed in release 5.0.0. Use {@link
   *     ConsensusCommitOperationAttributes#isImplicitPreReadEnabled(Put)} instead
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public boolean isImplicitPreReadEnabled() { // 判断是否启用隐式预读，用于Consensus Commit，已废弃
    return ConsensusCommitOperationAttributes.isImplicitPreReadEnabled(this); // 委托给ConsensusCommitOperationAttributes工具类
  }

  /**
   * Returns whether the insert mode is enabled for this Put. This is a utility method for Consensus
   * Commit.
   *
   * @return whether the insert mode is enabled for this Put
   * @deprecated As of release 3.15.0. Will be removed in release 5.0.0. Use {@link
   *     ConsensusCommitOperationAttributes#isInsertModeEnabled(Put)} instead
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  public boolean isInsertModeEnabled() { // 判断是否启用插入模式，用于Consensus Commit，已废弃
    return ConsensusCommitOperationAttributes.isInsertModeEnabled(this); // 委托给ConsensusCommitOperationAttributes工具类
  }

  @Override
  public void accept(OperationVisitor v) { // 访问者模式：接受访问者访问
    v.visit(this); // 调用访问者的visit方法，传入this
  }

  /**
   * Indicates whether some other object is "equal to" this object. The other object is considered
   * equal if:
   *
   * <ul>
   *   <li>both super class instances are equal and
   *   <li>it is also an {@code Put} and
   *   <li>both instances have the same values
   * </ul>
   *
   * @param o an object to be tested for equality
   * @return {@code true} if the other object is "equal to" this object otherwise {@code false}
   */
  @Override
  public boolean equals(Object o) { // 重写equals方法
    if (!super.equals(o)) { // 先检查父类是否相等
      return false; // 不相等则返回false
    }
    if (o == this) { // 检查是否是同一对象
      return true; // 同一对象返回true
    }
    if (!(o instanceof Put)) { // 检查是否是Put类型
      return false; // 不是Put类型返回false
    }
    Put other = (Put) o; // 强制转换为Put
    return columns.equals(other.columns); // 比较columns是否相等
  }

  @Override
  public int hashCode() { // 重写hashCode方法
    return Objects.hash(super.hashCode(), columns); // 组合父类hashCode和columns的hashCode
  }

  @Override
  public String toString() { // 重写toString方法，用于调试和日志
    return MoreObjects.toStringHelper(this) // 使用MoreObjects构建字符串
        .add("namespace", forNamespace()) // 添加命名空间
        .add("table", forTable()) // 添加表名
        .add("partitionKey", getPartitionKey()) // 添加分区键
        .add("clusteringKey", getClusteringKey()) // 添加聚簇键
        .add("consistency", getConsistency()) // 添加一致性级别
        .add("attributes", getAttributes()) // 添加属性
        .add("condition", getCondition()) // 添加条件
        .add("columns", getColumns()) // 添加列数据
        .toString(); // 生成最终字符串
  }
} // Put类结束，表示ScalarDB中的插入操作

