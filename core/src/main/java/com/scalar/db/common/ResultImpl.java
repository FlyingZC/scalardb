package com.scalar.db.common;

import com.google.common.collect.ImmutableMap;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.Column;
import com.scalar.db.io.Key;
import com.scalar.db.util.ScalarDbUtils;
import java.nio.ByteBuffer;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import javax.annotation.concurrent.Immutable;

@Immutable
public class ResultImpl extends AbstractResult { // ResultImpl是ScalarDB框架中Result接口的不可变实现类,负责封装从数据库查询返回的结果数据,提供类型安全的列值访问方法,继承自AbstractResult抽象类以复用通用逻辑

  private final ImmutableMap<String, Column<?>> columns; // 使用不可变Map存储列名到列对象的映射,确保查询结果不会被外部修改,Column<?>使用泛型支持多种数据类型
  private final TableMetadata metadata; // 表元数据对象,包含表的schema信息(如列名、列类型、分区键、集群键等),用于验证和解析查询结果

  public ResultImpl(Map<String, Column<?>> columns, TableMetadata metadata) { // 构造函数,初始化ResultImpl实例,接收列数据Map和表元数据,创建不可变的查询结果对象
    this.columns = ImmutableMap.copyOf(Objects.requireNonNull(columns)); // 使用Google Guava的ImmutableMap.copyOf创建列数据的不可变副本,Objects.requireNonNull确保columns参数不为null
    this.metadata = Objects.requireNonNull(metadata); // 保存表元数据引用,Objects.requireNonNull确保metadata参数不为null,后续用于分区键和集群键的提取
  }

  /** @deprecated As of release 3.8.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public Optional<Key> getPartitionKey() { // 获取分区键的已弃用方法,从3.8.0版本开始弃用,将在5.0.0版本移除,返回Optional包装的Key对象以处理可能不存在的情况
    return Optional.of(ScalarDbUtils.getPartitionKey(this, metadata)); // 使用ScalarDbUtils工具类根据当前Result对象和表元数据提取分区键,构造Optional对象返回
  }

  /** @deprecated As of release 3.8.0. Will be removed in release 5.0.0 */
  @Deprecated
  @Override
  public Optional<Key> getClusteringKey() { // 获取集群键的已弃用方法,从3.8.0版本开始弃用,将在5.0.0版本移除,返回Optional包装的Key对象以处理可能不存在的情况
    return ScalarDbUtils.getClusteringKey(this, metadata); // 使用ScalarDbUtils工具类根据当前Result对象和表元数据提取集群键,直接返回Optional对象
  }

  @Override
  public boolean isNull(String columnName) { // 判断指定列的值是否为null,用于处理数据库中的NULL值情况,返回true表示该列值为NULL
    checkIfExists(columnName); // 调用父类方法检查列名是否存在,如果不存在则抛出IllegalArgumentException异常
    Column<?> column = columns.get(columnName); // 从columns Map中根据列名获取对应的Column对象,用于后续的值检查
    assert column != null; // 断言column对象不为null,由于前面已通过checkIfExists检查,这里断言用于代码健壮性
    return column.hasNullValue(); // 调用Column对象的hasNullValue方法判断该列是否持有NULL值,返回布尔结果
  }

  @Override
  public boolean getBoolean(String columnName) { // 获取指定列的布尔值,用于处理数据库中的BOOLEAN类型数据,返回原始boolean值
    checkIfExists(columnName); // 调用父类方法检查列名是否存在,确保列名有效
    Column<?> column = columns.get(columnName); // 从columns Map中根据列名获取对应的Column对象
    assert column != null; // 断言column对象不为null,确保获取成功
    return column.getBooleanValue(); // 调用Column对象的getBooleanValue方法提取布尔值并返回
  }

  @Override
  public int getInt(String columnName) { // 获取指定列的整数值,用于处理数据库中的INT类型数据,返回原始int值
    checkIfExists(columnName); // 调用父类方法检查列名是否存在,确保列名有效
    Column<?> column = columns.get(columnName); // 从columns Map中根据列名获取对应的Column对象
    assert column != null; // 断言column对象不为null,确保获取成功
    return column.getIntValue(); // 调用Column对象的getIntValue方法提取整数值并返回
  }

  @Override
  public long getBigInt(String columnName) { // 获取指定列的长整型值,用于处理数据库中的BIGINT类型数据,返回原始long值
    checkIfExists(columnName); // 调用父类方法检查列名是否存在,确保列名有效
    Column<?> column = columns.get(columnName); // 从columns Map中根据列名获取对应的Column对象
    assert column != null; // 断言column对象不为null,确保获取成功
    return column.getBigIntValue(); // 调用Column对象的getBigIntValue方法提取长整型值并返回
  }

  @Override
  public float getFloat(String columnName) { // 获取指定列的单精度浮点值,用于处理数据库中的FLOAT类型数据,返回原始float值
    checkIfExists(columnName); // 调用父类方法检查列名是否存在,确保列名有效
    Column<?> column = columns.get(columnName); // 从columns Map中根据列名获取对应的Column对象
    assert column != null; // 断言column对象不为null,确保获取成功
    return column.getFloatValue(); // 调用Column对象的getFloatValue方法提取单精度浮点值并返回
  }

  @Override
  public double getDouble(String columnName) { // 获取指定列的双精度浮点值,用于处理数据库中的DOUBLE类型数据,返回原始double值
    checkIfExists(columnName); // 调用父类方法检查列名是否存在,确保列名有效
    Column<?> column = columns.get(columnName); // 从columns Map中根据列名获取对应的Column对象
    assert column != null; // 断言column对象不为null,确保获取成功
    return column.getDoubleValue(); // 调用Column对象的getDoubleValue方法提取双精度浮点值并返回
  }

  @Nullable
  @Override
  public String getText(String columnName) { // 获取指定列的文本值,用于处理数据库中的TEXT类型数据,返回String对象或null(如果列为NULL)
    checkIfExists(columnName); // 调用父类方法检查列名是否存在,确保列名有效
    Column<?> column = columns.get(columnName); // 从columns Map中根据列名获取对应的Column对象
    assert column != null; // 断言column对象不为null,确保获取成功
    return column.getTextValue(); // 调用Column对象的getTextValue方法提取文本值并返回,可能返回null
  }

  @Nullable
  @Override
  public ByteBuffer getBlobAsByteBuffer(String columnName) { // 获取指定列的二进制大对象值,以ByteBuffer形式返回,用于高效处理大量二进制数据,返回ByteBuffer或null
    checkIfExists(columnName); // 调用父类方法检查列名是否存在,确保列名有效
    Column<?> column = columns.get(columnName); // 从columns Map中根据列名获取对应的Column对象
    assert column != null; // 断言column对象不为null,确保获取成功
    return column.getBlobValueAsByteBuffer(); // 调用Column对象的getBlobValueAsByteBuffer方法提取二进制数据并包装为ByteBuffer返回
  }

  @Nullable
  @Override
  public byte[] getBlobAsBytes(String columnName) { // 获取指定列的二进制大对象值,以字节数组形式返回,适用于需要直接操作字节数组的场景,返回byte[]或null
    checkIfExists(columnName); // 调用父类方法检查列名是否存在,确保列名有效
    Column<?> column = columns.get(columnName); // 从columns Map中根据列名获取对应的Column对象
    assert column != null; // 断言column对象不为null,确保获取成功
    return column.getBlobValueAsBytes(); // 调用Column对象的getBlobValueAsBytes方法提取二进制数据并返回字节数组
  }

  @Nullable
  @Override
  public LocalDate getDate(String columnName) { // 获取指定列的日期值,用于处理数据库中的DATE类型数据,返回LocalDate对象或null
    checkIfExists(columnName); // 调用父类方法检查列名是否存在,确保列名有效
    Column<?> column = columns.get(columnName); // 从columns Map中根据列名获取对应的Column对象
    assert column != null; // 断言column对象不为null,确保获取成功
    return column.getDateValue(); // 调用Column对象的getDateValue方法提取日期值并返回LocalDate对象
  }

  @Nullable
  @Override
  public LocalTime getTime(String columnName) { // 获取指定列的时间值,用于处理数据库中的TIME类型数据,返回LocalTime对象或null
    checkIfExists(columnName); // 调用父类方法检查列名是否存在,确保列名有效
    Column<?> column = columns.get(columnName); // 从columns Map中根据列名获取对应的Column对象
    assert column != null; // 断言column对象不为null,确保获取成功
    return column.getTimeValue(); // 调用Column对象的getTimeValue方法提取时间值并返回LocalTime对象
  }

  @Nullable
  @Override
  public LocalDateTime getTimestamp(String columnName) { // 获取指定列的时间戳值,用于处理数据库中的TIMESTAMP类型数据(不带时区),返回LocalDateTime对象或null
    checkIfExists(columnName); // 调用父类方法检查列名是否存在,确保列名有效
    Column<?> column = columns.get(columnName); // 从columns Map中根据列名获取对应的Column对象
    assert column != null; // 断言column对象不为null,确保获取成功
    return column.getTimestampValue(); // 调用Column对象的getTimestampValue方法提取时间戳值并返回LocalDateTime对象
  }

  @Nullable
  @Override
  public Instant getTimestampTZ(String columnName) { // 获取指定列的带时区的时间戳值,用于处理数据库中的TIMESTAMP_TZ类型数据,返回Instant对象或null
    checkIfExists(columnName); // 调用父类方法检查列名是否存在,确保列名有效
    Column<?> column = columns.get(columnName); // 从columns Map中根据列名获取对应的Column对象
    assert column != null; // 断言column对象不为null,确保获取成功
    return column.getTimestampTZValue(); // 调用Column对象的getTimestampTZValue方法提取带时区的时间戳值并返回Instant对象
  }

  @Nullable
  @Override
  public Object getAsObject(String columnName) { // 获取指定列的值作为通用Object对象,用于不关心具体类型的场景或动态类型处理,返回Object或null
    checkIfExists(columnName); // 调用父类方法检查列名是否存在,确保列名有效
    Column<?> column = columns.get(columnName); // 从columns Map中根据列名获取对应的Column对象
    assert column != null; // 断言column对象不为null,确保获取成功
    return column.getValueAsObject(); // 调用Column对象的getValueAsObject方法提取值并转换为Object类型返回
  }

  @Override
  public boolean contains(String columnName) { // 检查结果中是否包含指定列名,用于判断某列是否存在于查询结果中,返回true表示包含该列
    return columns.containsKey(columnName); // 直接调用ImmutableMap的containsKey方法检查列名是否存在于columns Map中
  }

  @Override
  public Set<String> getContainedColumnNames() { // 获取结果中包含的所有列名集合,用于遍历或检查结果中的列,返回不可变的列名Set
    return columns.keySet(); // 返回ImmutableMap的keySet,包含所有列名的不可变集合
  }

  @Override
  public Map<String, Column<?>> getColumns() { // 获取所有列的Map映射,用于批量访问或传递列数据,返回不可变的列Map
    return columns; // 直接返回ImmutableMap对象,由于是不可变Map,外部无法修改,安全返回
  }
}