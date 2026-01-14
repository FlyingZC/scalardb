package com.scalar.db.io;

import com.google.common.base.MoreObjects;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.Ordering;
import com.scalar.db.common.CoreError;
import com.scalar.db.util.ScalarDbUtils;

import javax.annotation.Nonnull;
import javax.annotation.concurrent.Immutable;
import java.nio.ByteBuffer;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import static com.google.common.base.Preconditions.checkNotNull;

/**
 * An abstraction for keys
 *
 * @author Hiroyuki Yamada
 */
@Immutable
public final class Key implements Comparable<Key>, Iterable<Value<?>> { // Key类：表示数据库键的不可变抽象，用于标识和定位数据记录，支持比较和迭代操作，在ScalarDB中用于分区键和聚簇键的表示
  private final List<Column<?>> columns; // 成员变量：存储组成此键的所有列的列表，列的顺序决定了键的排序和比较逻辑

  /**
   * Constructs a {@code Key} with the specified {@link Value}s
   *
   * @param values one or more {@link Value}s which this key is composed of
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
   */
  @Deprecated
  public Key(Value<?>... values) { // 构造函数：使用可变参数的Value对象创建Key实例，已废弃，建议使用静态工厂方法
    checkNotNull(values); // 检查参数不为空
    this.columns = new ArrayList<>(values.length); // 初始化列列表，容量为values的长度
    Arrays.stream(values).map(ScalarDbUtils::toColumn).forEach(columns::add); // 将Value对象流转换为Column对象并添加到列列表中
  }

  /**
   * Constructs a {@code Key} with the specified list of {@link Value}s
   *
   * @param values a list of {@link Value}s which this key is composed of
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
   */
  @Deprecated
  public Key(List<Value<?>> values) { // 构造函数：使用Value列表创建Key实例，已废弃，建议使用静态工厂方法
    checkNotNull(values); // 检查参数不为空
    this.columns = new ArrayList<>(values.size()); // 初始化列列表，容量为values的大小
    values.stream().map(ScalarDbUtils::toColumn).forEach(columns::add); // 将Value对象流转换为Column对象并添加到列列表中
  }

  /**
   * Constructs a {@code Key} with the specified list of {@link Column}s
   *
   * @param columns a list of {@link Column}s which this key is composed of
   */
  private Key(Collection<Column<?>> columns) { // 私有构造函数：使用Column集合创建Key实例，供内部使用
    checkNotNull(columns); // 检查参数不为空
    this.columns = new ArrayList<>(columns); // 初始化列列表并复制传入的列集合
  }

  /**
   * Constructs a {@code Key} with a single column with a BOOLEAN type
   *
   * @param columnName a column name
   * @param booleanValue a BOOLEAN value of the column
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link
   *     #ofBoolean(String, boolean)} instead
   */
  @Deprecated
  public Key(String columnName, boolean booleanValue) { // 构造函数：创建包含单个BOOLEAN类型列的Key实例，已废弃
    columns = Collections.singletonList(BooleanColumn.of(columnName, booleanValue)); // 创建包含单个布尔列的不可变列表
  }

  /**
   * Constructs a {@code Key} with a single column with an INT type
   *
   * @param columnName a column name
   * @param intValue an INT value of the column
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link #ofInt(String,
   *     int)} instead
   */
  @Deprecated
  public Key(String columnName, int intValue) { // 构造函数：创建包含单个INT类型列的Key实例，已废弃
    columns = Collections.singletonList(IntColumn.of(columnName, intValue)); // 创建包含单个整数列的不可变列表
  }

  /**
   * Constructs a {@code Key} with a single column with a BIGINT type
   *
   * @param columnName a column name
   * @param bigIntValue a BIGINT value of the column
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link #ofBigInt(String,
   *     long)} instead
   */
  @Deprecated
  public Key(String columnName, long bigIntValue) { // 构造函数：创建包含单个BIGINT类型列的Key实例，已废弃
    columns = Collections.singletonList(BigIntColumn.of(columnName, bigIntValue)); // 创建包含单个长整型列的不可变列表
  }

  /**
   * Constructs a {@code Key} with a single column with a FLOAT type
   *
   * @param columnName a column name
   * @param floatValue a FLOAT value of the column
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link #ofFloat(String,
   *     float)} instead
   */
  @Deprecated
  public Key(String columnName, float floatValue) { // 构造函数：创建包含单个FLOAT类型列的Key实例，已废弃
    columns = Collections.singletonList(FloatColumn.of(columnName, floatValue)); // 创建包含单个浮点列的不可变列表
  }

  /**
   * Constructs a {@code Key} with a single column with a DOUBLE type
   *
   * @param columnName a column name
   * @param doubleValue a DOUBLE value of the column
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link #ofDouble(String,
   *     double)} instead
   */
  @Deprecated
  public Key(String columnName, double doubleValue) { // 构造函数：创建包含单个DOUBLE类型列的Key实例，已废弃
    columns = Collections.singletonList(DoubleColumn.of(columnName, doubleValue)); // 创建包含单个双精度浮点列的不可变列表
  }

  /**
   * Constructs a {@code Key} with a single column with a TEXT type
   *
   * @param columnName a column name
   * @param textValue a TEXT value of the column
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link #ofText(String,
   *     String)} instead
   */
  @Deprecated
  public Key(String columnName, String textValue) { // 构造函数：创建包含单个TEXT类型列的Key实例，已废弃
    columns = Collections.singletonList(TextColumn.of(columnName, textValue)); // 创建包含单个文本列的不可变列表
  }

  /**
   * Constructs a {@code Key} with a single column with a BLOB type from a byte array
   *
   * @param columnName a column name
   * @param blobValue a BLOB value of the column
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link #ofBlob(String,
   *     byte[])} instead
   */
  @Deprecated
  public Key(String columnName, byte[] blobValue) { // 构造函数：使用字节数组创建包含单个BLOB类型列的Key实例，已废弃
    columns = Collections.singletonList(BlobColumn.of(columnName, blobValue)); // 创建包含单个二进制大对象列的不可变列表
  }

  /**
   * Constructs a {@code Key} with a single column with a BLOB type from a ByteBuffer
   *
   * @param columnName a column name
   * @param blobValue a BLOB value of the column
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link #ofBlob(String,
   *     ByteBuffer)} instead
   */
  @Deprecated
  public Key(String columnName, ByteBuffer blobValue) { // 构造函数：使用ByteBuffer创建包含单个BLOB类型列的Key实例，已废弃
    columns = Collections.singletonList(BlobColumn.of(columnName, blobValue)); // 创建包含单个二进制大对象列的不可变列表
  }

  /**
   * Constructs a {@code Key} with two columns
   *
   * @param n1 a column name of the 1st column
   * @param v1 a value of the 1st column
   * @param n2 a column name of the 2nd column
   * @param v2 a value of the 2nd column
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link #of(String,
   *     Object, String, Object)} instead
   */
  @Deprecated
  public Key(String n1, Object v1, String n2, Object v2) { // 构造函数：创建包含两个列的Key实例，已废弃
    columns = Arrays.asList(toColumn(n1, v1), toColumn(n2, v2)); // 将两个键值对转换为Column对象并创建列表
  }

  /**
   * Constructs a {@code Key} with three columns
   *
   * @param n1 a column name of the 1st column
   * @param v1 a value of the 1st column
   * @param n2 a column name of the 2nd column
   * @param v2 a value of the 2nd column
   * @param n3 a column name of the 3rd column
   * @param v3 a value of the 3rd column
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link #of(String,
   *     Object, String, Object, String, Object)} instead
   */
  @Deprecated
  public Key(String n1, Object v1, String n2, Object v2, String n3, Object v3) { // 构造函数：创建包含三个列的Key实例，已废弃
    columns = Arrays.asList(toColumn(n1, v1), toColumn(n2, v2), toColumn(n3, v3)); // 将三个键值对转换为Column对象并创建列表
  }

  /**
   * Constructs a {@code Key} with four columns
   *
   * @param n1 a column name of the 1st column
   * @param v1 a value of the 1st column
   * @param n2 a column name of the 2nd column
   * @param v2 a value of the 2nd column
   * @param n3 a column name of the 3rd column
   * @param v3 a value of the 3rd column
   * @param n4 a column of the 4th column
   * @param v4 a value of the 4th column
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link #of(String,
   *     Object, String, Object, String, Object, String, Object)} instead
   */
  @Deprecated
  public Key(
      String n1, Object v1, String n2, Object v2, String n3, Object v3, String n4, Object v4) { // 构造函数：创建包含四个列的Key实例，已废弃
    columns = Arrays.asList(toColumn(n1, v1), toColumn(n2, v2), toColumn(n3, v3), toColumn(n4, v4)); // 将四个键值对转换为Column对象并创建列表
  }

  /**
   * Constructs a {@code Key} with five columns
   *
   * @param n1 a column name of the 1st column
   * @param v1 a value of the 1st column
   * @param n2 a column name of the 2nd column
   * @param v2 a value of the 2nd column
   * @param n3 a column name of the 3rd column
   * @param v3 a value of the 3rd column
   * @param n4 a column of the 4th column
   * @param v4 a value of the 4th column
   * @param n5 a column of the 5th column
   * @param v5 a value of the 5th column
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0. Use {@link #of(String,
   *     Object, String, Object, String, Object, String, Object, String, Object)} instead
   */
  @Deprecated
  public Key(
      String n1,
      Object v1,
      String n2,
      Object v2,
      String n3,
      Object v3,
      String n4,
      Object v4,
      String n5,
      Object v5) { // 构造函数：创建包含五个列的Key实例，已废弃
    columns =
        Arrays.asList(
            toColumn(n1, v1),
            toColumn(n2, v2),
            toColumn(n3, v3),
            toColumn(n4, v4),
            toColumn(n5, v5)); // 将五个键值对转换为Column对象并创建列表
  }

  private Column<?> toColumn(String name, Object value) { // 私有辅助方法：将列名和值对象转换为对应类型的Column对象
    if (value instanceof Boolean) { // 判断值是否为Boolean类型
      return BooleanColumn.of(name, (Boolean) value); // 创建布尔类型列
    } else if (value instanceof Integer) { // 判断值是否为Integer类型
      return IntColumn.of(name, (Integer) value); // 创建整数类型列
    } else if (value instanceof Long) { // 判断值是否为Long类型
      return BigIntColumn.of(name, (Long) value); // 创建长整型列
    } else if (value instanceof Float) { // 判断值是否为Float类型
      return FloatColumn.of(name, (Float) value); // 创建浮点类型列
    } else if (value instanceof Double) { // 判断值是否为Double类型
      return DoubleColumn.of(name, (Double) value); // 创建双精度浮点类型列
    } else if (value instanceof String) { // 判断值是否为String类型
      return TextColumn.of(name, (String) value); // 创建文本类型列
    } else if (value instanceof byte[]) { // 判断值是否为字节数组
      return BlobColumn.of(name, (byte[]) value); // 创建二进制大对象列
    } else if (value instanceof ByteBuffer) { // 判断值是否为ByteBuffer
      return BlobColumn.of(name, (ByteBuffer) value); // 创建二进制大对象列
    } else if (value instanceof LocalDate) { // 判断值是否为LocalDate
      return DateColumn.of(name, (LocalDate) value); // 创建日期类型列
    } else if (value instanceof LocalTime) { // 判断值是否为LocalTime
      return TimeColumn.of(name, (LocalTime) value); // 创建时间类型列
    } else if (value instanceof LocalDateTime) { // 判断值是否为LocalDateTime
      return TimestampColumn.of(name, (LocalDateTime) value); // 创建时间戳类型列
    } else if (value instanceof Instant) { // 判断值是否为Instant
      return TimestampTZColumn.of(name, (Instant) value); // 创建带时区时间戳类型列
    } else { // 值类型不支持
      throw new IllegalArgumentException(
          CoreError.KEY_BUILD_ERROR_UNSUPPORTED_TYPE.buildMessage(
              name, value.getClass().getName())); // 抛出异常，提示不支持的类型
    }
  }

  /**
   * Returns the list of {@code Value} which this key is composed of.
   *
   * <p>This method is primarily for internal use. Breaking changes can and will be introduced to
   * this method. Users should not depend on it.
   *
   * @return list of {@code Value} which this key is composed of
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
   */
  @Deprecated
  @Nonnull
  public List<Value<?>> get() { // 方法：返回组成此键的Value列表，已废弃，主要供内部使用
    return columns.stream().map(ScalarDbUtils::toValue).collect(Collectors.toList()); // 将Column流转换为Value流并收集为列表
  }

  /**
   * Returns the list of {@code Column} which this key is composed of.
   *
   * <p>This method is primarily for internal use. Breaking changes can and will be introduced to
   * this method. Users should not depend on it.
   *
   * @return list of {@code Column} which this key is composed of
   */
  public List<Column<?>> getColumns() { // 方法：返回组成此键的Column列表的不可变副本，主要供内部使用
    return ImmutableList.copyOf(columns); // 返回列列表的不可变副本以保证线程安全
  }

  /**
   * Returns the size of the list of columns which this key is composed of.
   *
   * @return the size of list of columns which this key is composed of
   */
  public int size() { // 方法：返回此键包含的列数量
    return columns.size(); // 返回列列表的大小
  }

  /**
   * Return the column name of the i-th column which this key is composed of.
   *
   * @param i the position of the column which this key is composed of
   * @return the column name of the i-th column which this key is composed of
   */
  public String getColumnName(int i) { // 方法：返回指定位置的列名
    return columns.get(i).getName(); // 获取并返回第i个列的名称
  }

  /**
   * Returns the BOOLEAN value of the i-th column which this key is composed of.
   *
   * @param i the position of the column which this key is composed of
   * @return the BOOLEAN value of the i-th column which this key is composed of
   */
  public boolean getBooleanValue(int i) { // 方法：返回指定位置列的布尔值
    return columns.get(i).getBooleanValue(); // 获取并返回第i个列的布尔值
  }

  /**
   * Returns the INT value of the i-th column which this key is composed of.
   *
   * @param i the position of the column which this key is composed of
   * @return the INT value of the i-th column which this key is composed of
   */
  public int getIntValue(int i) { // 方法：返回指定位置列的整数值
    return columns.get(i).getIntValue(); // 获取并返回第i个列的整数值
  }

  /**
   * Returns the BIGINT value of the i-th column which this key is composed of.
   *
   * @param i the position of the column which this key is composed of
   * @return the BIGINT value of the i-th column which this key is composed of
   */
  public long getBigIntValue(int i) { // 方法：返回指定位置列的长整型值
    return columns.get(i).getBigIntValue(); // 获取并返回第i个列的长整型值
  }

  /**
   * Returns the FLOAT value of the i-th column which this key is composed of.
   *
   * @param i the position of the column which this key is composed of
   * @return the FLOAT value of the i-th column which this key is composed of
   */
  public float getFloatValue(int i) { // 方法：返回指定位置列的浮点值
    return columns.get(i).getFloatValue(); // 获取并返回第i个列的浮点值
  }

  /**
   * Returns the DOUBLE value of the i-th column which this key is composed of.
   *
   * @param i the position of the column which this key is composed of
   * @return the DOUBLE value of the i-th column which this key is composed of
   */
  public double getDoubleValue(int i) { // 方法：返回指定位置列的双精度浮点值
    return columns.get(i).getDoubleValue(); // 获取并返回第i个列的双精度浮点值
  }

  /**
   * Returns the TEXT value of the i-th column which this key is composed of.
   *
   * @param i the position of the column which this key is composed of
   * @return the TEXT value of the i-th column which this key is composed of
   */
  public String getTextValue(int i) { // 方法：返回指定位置列的文本值
    return columns.get(i).getTextValue(); // 获取并返回第i个列的文本值
  }

  /**
   * Returns the BLOB value of the i-th column which this key is composed of as a ByteBuffer type.
   *
   * @param i the position of the column which this key is composed of
   * @return the BLOB value of the i-th column which this key is composed of as a ByteBuffer type
   */
  public ByteBuffer getBlobValue(int i) { // 方法：返回指定位置列的二进制大对象值，以ByteBuffer形式
    return getBlobValueAsByteBuffer(i); // 调用getBlobValueAsByteBuffer方法获取值
  }

  /**
   * Returns the BLOB value of the i-th column which this key is composed of as a ByteBuffer type.
   *
   * @param i the position of the column which this key is composed of
   * @return the BLOB value of the i-th column which this key is composed of as a ByteBuffer type
   */
  public ByteBuffer getBlobValueAsByteBuffer(int i) { // 方法：返回指定位置列的二进制大对象值，以ByteBuffer形式
    return columns.get(i).getBlobValueAsByteBuffer(); // 获取并返回第i个列的ByteBuffer形式二进制值
  }

  /**
   * Returns the BLOB value of the i-th column which this key is composed of as a byte array type.
   *
   * @param i the position of the column which this key is composed of
   * @return the BLOB value of the i-th column which this key is composed of as a byte array type
   */
  public byte[] getBlobValueAsBytes(int i) { // 方法：返回指定位置列的二进制大对象值，以字节数组形式
    return columns.get(i).getBlobValueAsBytes(); // 获取并返回第i个列的字节数组形式二进制值
  }

  /**
   * Returns the DATE value of the i-th column which this key is composed of.
   *
   * @param i the position of the column which this key is composed of
   * @return the DATE value of the i-th column which this key is composed of as LocalDate type
   */
  public LocalDate getDateValue(int i) { // 方法：返回指定位置列的日期值，以LocalDate形式
    return columns.get(i).getDateValue(); // 获取并返回第i个列的LocalDate形式日期值
  }

  /**
   * Returns the TIME value of the i-th column which this key is composed of.
   *
   * @param i the position of the column which this key is composed of
   * @return the TIME value of the i-th column which this key is composed of as LocalTime type
   */
  public LocalTime getTimeValue(int i) { // 方法：返回指定位置列的时间值，以LocalTime形式
    return columns.get(i).getTimeValue(); // 获取并返回第i个列的LocalTime形式时间值
  }

  /**
   * Returns the TIMESTAMP value of the i-th column which this key is composed of.
   *
   * @param i the position of the column which this key is composed of
   * @return the TIMESTAMP value of the i-th column which this key is composed of as LocalDateTime
   *     type
   */
  public LocalDateTime getTimestampValue(int i) { // 方法：返回指定位置列的时间戳值，以LocalDateTime形式
    return columns.get(i).getTimestampValue(); // 获取并返回第i个列的LocalDateTime形式时间戳值
  }

  /**
   * Returns the TIMESTAMPTZ value of the i-th column which this key is composed of.
   *
   * @param i the position of the column which this key is composed of
   * @return the TIMESTAMPTZ value of the i-th column which this key is composed of as Instant type
   */
  public Instant getTimestampTZValue(int i) { // 方法：返回指定位置列的带时区时间戳值，以Instant形式
    return columns.get(i).getTimestampTZValue(); // 获取并返回第i个列的Instant形式带时区时间戳值
  }

  /**
   * Returns the value of the i-th column which this key is composed of as an Object type.
   *
   * <p>If the columns is a BOOLEAN type, it returns a {@code Boolean} object. If the columns is an
   * INT type, it returns an {@code Integer} object. If the columns is a BIGINT type, it returns a
   * {@code LONG} object. If the columns is a FLOAT type, it returns a {@code FLOAT} object. If the
   * columns is a DOUBLE type, it returns a {@code DOUBLE} object. If the columns is a TEXT type, it
   * returns a {@code String} object. If the columns is a BLOB type, it returns a {@code ByteBuffer}
   * object.
   *
   * @param i the position of the column which this key is composed of
   * @return the value of the i-th column which this key is composed of as an Object type
   */
  public Object getValueAsObject(int i) { // 方法：返回指定位置列的值，以Object形式，根据具体类型返回对应的包装类型对象
    return columns.get(i).getValueAsObject(); // 获取并返回第i个列的Object形式值
  }

  @Override
  public int hashCode() { // 方法：计算Key对象的哈希码，基于列列表的哈希值
    return Objects.hash(columns); // 使用Objects工具类计算列列表的哈希码
  }

  /**
   * Indicates whether some other object is "equal to" this object. The other object is considered
   * equal if:
   *
   * <ul>
   *   <li>both super class instances are equal and
   *   <li>it is also an {@code Key} and
   *   <li>both instances have the same list of {@code Value}s
   * </ul>
   *
   * @param o an object to be tested for equality
   * @return {@code true} if the other object is "equal to" this object otherwise {@code false}
   */
  @Override
  public boolean equals(Object o) { // 方法：判断此Key对象是否与另一个对象相等
    if (o == this) { // 检查是否为同一个对象引用
      return true; // 相同对象引用直接返回true
    }
    if (!(o instanceof Key)) { // 检查对象是否为Key类型
      return false; // 不是Key类型返回false
    }
    Key that = (Key) o; // 将对象转换为Key类型
    return columns.equals(that.columns); // 比较两个Key的列列表是否相等
  }

  @Override
  public String toString() { // 方法：返回Key对象的字符串表示
    MoreObjects.ToStringHelper helper = MoreObjects.toStringHelper(this); // 创建ToStringHelper对象用于构建字符串
    columns.forEach(helper::addValue); // 将每个列的值添加到字符串构建器中
    return helper.toString(); // 返回构建的字符串
  }

  /**
   * @return an iterator of the values which this key is composed of
   * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
   */
  @Deprecated
  @Nonnull
  @Override
  public Iterator<Value<?>> iterator() { // 方法：返回遍历Key中Value的迭代器，已废弃
    return new Iterator<Value<?>>() { // 创建并返回一个匿名内部类迭代器

      private final Iterator<Column<?>> iterator = columns.iterator(); // 成员变量：持有列列表的迭代器

      @Override
      public boolean hasNext() { // 方法：检查是否还有下一个元素
        return iterator.hasNext(); // 委托给底层列迭代器的hasNext方法
      }

      @Override
      public Value<?> next() { // 方法：返回下一个Value元素
        return ScalarDbUtils.toValue(iterator.next()); // 将下一个Column转换为Value并返回
      }
    };
  }

  @Override
  public int compareTo(Key o) { // 方法：实现Comparable接口，比较两个Key的大小，按字典序比较列
    return Ordering.<Column<?>>natural().lexicographical().compare(columns, o.columns); // 使用Guava的Ordering进行自然排序的字典序比较
  }

  /**
   * Creates a {@code Key} object with a single column with a BOOLEAN type
   *
   * @param columnName a column name
   * @param value a BOOLEAN value of the column
   * @return a {@code Key} object
   */
  public static Key ofBoolean(String columnName, boolean value) { // 静态工厂方法：创建包含单个BOOLEAN类型列的Key对象
    return new Key(columnName, value); // 调用构造函数创建Key实例
  }

  /**
   * Creates a {@code Key} object with a single column with an INT type
   *
   * @param columnName a column name
   * @param value an INT value of the column
   * @return a {@code Key} object
   */
  public static Key ofInt(String columnName, int value) { // 静态工厂方法：创建包含单个INT类型列的Key对象
    return new Key(columnName, value); // 调用构造函数创建Key实例
  }

  /**
   * Creates a {@code Key} object with a single column with a BIGINT type
   *
   * @param columnName a column name
   * @param value a BIGINT value of the column
   * @return a {@code Key} object
   */
  public static Key ofBigInt(String columnName, long value) { // 静态工厂方法：创建包含单个BIGINT类型列的Key对象
    return new Key(columnName, value); // 调用构造函数创建Key实例
  }

  /**
   * Creates a {@code Key} object with a single column with a FLOAT type
   *
   * @param columnName a column name
   * @param value a FLOAT value of the column
   * @return a {@code Key} object
   */
  public static Key ofFloat(String columnName, float value) { // 静态工厂方法：创建包含单个FLOAT类型列的Key对象
    return new Key(columnName, value); // 调用构造函数创建Key实例
  }

  /**
   * Creates a {@code Key} object with a single column with a DOUBLE type
   *
   * @param columnName a column name
   * @param value a DOUBLE value of the column
   * @return a {@code Key} object
   */
  public static Key ofDouble(String columnName, double value) { // 静态工厂方法：创建包含单个DOUBLE类型列的Key对象
    return new Key(columnName, value); // 调用构造函数创建Key实例
  }

  /**
   * Creates a {@code Key} object with a single column with a TEXT type
   *
   * @param columnName a column name
   * @param value a TEXT value of the column
   * @return a {@code Key} object
   */
  public static Key ofText(String columnName, String value) { // 静态工厂方法：创建包含单个TEXT类型列的Key对象
    return new Key(columnName, value); // 调用构造函数创建Key实例
  }

  /**
   * Creates a {@code Key} object with a single column with a BLOB type from a byte array
   *
   * @param columnName a column name
   * @param value a TEXT value of the column
   * @return a {@code Key} object
   */
  public static Key ofBlob(String columnName, byte[] value) { // 静态工厂方法：使用字节数组创建包含单个BLOB类型列的Key对象
    return new Key(columnName, value); // 调用构造函数创建Key实例
  }

  /**
   * Creates a {@code Key} object with a single column with a BLOB type from a ByteBuffer
   *
   * @param columnName a column name
   * @param value a TEXT value of the column
   * @return a {@code Key} object
   */
  public static Key ofBlob(String columnName, ByteBuffer value) { // 静态工厂方法：使用ByteBuffer创建包含单个BLOB类型列的Key对象
    return new Key(columnName, value); // 调用构造函数创建Key实例
  }

  /**
   * Creates a {@code Key} object with a single column with a DATE type
   *
   * @param columnName a column name
   * @param value a DATE value of the column as LocalDate type
   * @return a {@code Key} object
   */
  public static Key ofDate(String columnName, LocalDate value) { // 静态工厂方法：创建包含单个DATE类型列的Key对象
    return new Key(Collections.singletonList(DateColumn.of(columnName, value))); // 创建DateColumn并包装为单元素列表后构造Key
  }

  /**
   * Creates a {@code Key} object with a single column with a TIME type
   *
   * @param columnName a column name
   * @param value a TIME value of the column as LocalTime type
   * @return a {@code Key} object
   */
  public static Key ofTime(String columnName, LocalTime value) { // 静态工厂方法：创建包含单个TIME类型列的Key对象
    return new Key(Collections.singletonList(TimeColumn.of(columnName, value))); // 创建TimeColumn并包装为单元素列表后构造Key
  }

  /**
   * Creates a {@code Key} object with a single column with a TIMESTAMP type
   *
   * @param columnName a column name
   * @param value a TIMESTAMP value of the column as LocalDateTime type
   * @return a {@code Key} object
   */
  public static Key ofTimestamp(String columnName, LocalDateTime value) { // 静态工厂方法：创建包含单个TIMESTAMP类型列的Key对象
    return new Key(Collections.singletonList(TimestampColumn.of(columnName, value))); // 创建TimestampColumn并包装为单元素列表后构造Key
  }

  /**
   * Creates a {@code Key} object with a single column with a TIMESTAMPTZ type
   *
   * @param columnName a column name
   * @param value a TIMESTAMPTZ value of the column as LocalDateTime type
   * @return a {@code Key} object
   */
  public static Key ofTimestampTZ(String columnName, Instant value) { // 静态工厂方法：创建包含单个TIMESTAMPTZ类型列的Key对象
    return new Key(Collections.singletonList(TimestampTZColumn.of(columnName, value))); // 创建TimestampTZColumn并包装为单元素列表后构造Key
  }

  /**
   * Create an empty {@code Key} object
   *
   * @return an empty {@code Key} object
   */
  public static Key of() { // 静态工厂方法：创建空的Key对象
    return new Key(); // 调用无参构造函数创建空Key实例
  }

  /**
   * Create a {@code Key} object with two columns
   *
   * @param n1 a column name of the 1st column
   * @param v1 a value of the 1st column
   * @param n2 a column name of the 2nd column
   * @param v2 a value of the 2nd column
   * @return a {@code Key} object
   */
  public static Key of(String n1, Object v1, String n2, Object v2) { // 静态工厂方法：创建包含两个列的Key对象
    return new Key(n1, v1, n2, v2); // 调用构造函数创建Key实例
  }

  /**
   * Create a {@code Key} object with three columns
   *
   * @param n1 a column name of the 1st column
   * @param v1 a value of the 1st column
   * @param n2 a column name of the 2nd column
   * @param v2 a value of the 2nd column
   * @param n3 a column name of the 3rd column
   * @param v3 a value of the 3rd column
   * @return a {@code Key} object
   */
  public static Key of(String n1, Object v1, String n2, Object v2, String n3, Object v3) { // 静态工厂方法：创建包含三个列的Key对象
    return new Key(n1, v1, n2, v2, n3, v3); // 调用构造函数创建Key实例
  }

  /**
   * Create a {@code Key} object with four columns
   *
   * @param n1 a column name of the 1st column
   * @param v1 a value of the 1st column
   * @param n2 a column name of the 2nd column
   * @param v2 a value of the 2nd column
   * @param n3 a column name of the 3rd column
   * @param v3 a value of the 3rd column
   * @param n4 a column of the 4th column
   * @param v4 a value of the 4th column
   * @return a {@code Key} object
   */
  public static Key of(
      String n1, Object v1, String n2, Object v2, String n3, Object v3, String n4, Object v4) { // 静态工厂方法：创建包含四个列的Key对象
    return new Key(n1, v1, n2, v2, n3, v3, n4, v4); // 调用构造函数创建Key实例
  }

  /**
   * Create a {@code Key} object with five columns
   *
   * @param n1 a column name of the 1st column
   * @param v1 a value of the 1st column
   * @param n2 a column name of the 2nd column
   * @param v2 a value of the 2nd column
   * @param n3 a column name of the 3rd column
   * @param v3 a value of the 3rd column
   * @param n4 a column of the 4th column
   * @param v4 a value of the 4th column
   * @param n5 a column of the 5th column
   * @param v5 a value of the 5th column
   * @return a {@code Key} object
   */
  public static Key of(
      String n1,
      Object v1,
      String n2,
      Object v2,
      String n3,
      Object v3,
      String n4,
      Object v4,
      String n5,
      Object v5) { // 静态工厂方法：创建包含五个列的Key对象
    return new Key(n1, v1, n2, v2, n3, v3, n4, v4, n5, v5); // 调用构造函数创建Key实例
  }

  /**
   * Returns a new builder instance
   *
   * @return a new builder instance
   */
  public static Builder newBuilder() { // 静态工厂方法：返回一个新的Builder实例用于构建Key对象
    return new Builder(); // 创建并返回新的Builder对象
  }

  /** A builder class that builds a {@code Key} instance */
  public static final class Builder { // Builder内部类：用于逐步构建Key对象的构建器，采用建造者设计模式
    private final List<Column<?>> columns = new ArrayList<>(); // 成员变量：存储构建过程中的列列表

    private Builder() {} // 私有构造函数：防止外部直接实例化Builder

    /**
     * Adds BOOLEAN value as an element of Key.
     *
     * @param columnName a column name to add
     * @param value a BOOLEAN value to add
     * @return a builder object
     */
    public Builder addBoolean(String columnName, boolean value) { // 方法：向Builder中添加一个BOOLEAN类型的列
      columns.add(BooleanColumn.of(columnName, value)); // 创建BooleanColumn并添加到列列表
      return this; // 返回Builder自身以支持链式调用
    }

    /**
     * Adds INT value as an element of Key.
     *
     * @param columnName a column name to add
     * @param value a INT value to add
     * @return a builder object
     */
    public Builder addInt(String columnName, int value) { // 方法：向Builder中添加一个INT类型的列
      columns.add(IntColumn.of(columnName, value)); // 创建IntColumn并添加到列列表
      return this; // 返回Builder自身以支持链式调用
    }

    /**
     * Adds BIGINT value as an element of Key.
     *
     * @param columnName a column name to add
     * @param value a BIGINT value to add
     * @return a builder object
     */
    public Builder addBigInt(String columnName, long value) { // 方法：向Builder中添加一个BIGINT类型的列
      columns.add(BigIntColumn.of(columnName, value)); // 创建BigIntColumn并添加到列列表
      return this; // 返回Builder自身以支持链式调用
    }

    /**
     * Adds FLOAT value as an element of Key.
     *
     * @param columnName a column name to add
     * @param value a FLOAT value to add
     * @return a builder object
     */
    public Builder addFloat(String columnName, float value) { // 方法：向Builder中添加一个FLOAT类型的列
      columns.add(FloatColumn.of(columnName, value)); // 创建FloatColumn并添加到列列表
      return this; // 返回Builder自身以支持链式调用
    }

    /**
     * Adds DOUBLE value as an element of Key.
     *
     * @param columnName a column name to add
     * @param value a DOUBLE value to add
     * @return a builder object
     */
    public Builder addDouble(String columnName, double value) { // 方法：向Builder中添加一个DOUBLE类型的列
      columns.add(DoubleColumn.of(columnName, value)); // 创建DoubleColumn并添加到列列表
      return this; // 返回Builder自身以支持链式调用
    }

    /**
     * Adds TEXT value as an element of Key.
     *
     * @param columnName a column name to add
     * @param value a TEXT value to add
     * @return a builder object
     */
    public Builder addText(String columnName, String value) { // 方法：向Builder中添加一个TEXT类型的列
      columns.add(TextColumn.of(columnName, value)); // 创建TextColumn并添加到列列表
      return this; // 返回Builder自身以支持链式调用
    }

    /**
     * Adds BLOB value as an element of Key with a byte array.
     *
     * @param columnName a column name to add
     * @param value a BLOB value to add
     * @return a builder object
     */
    public Builder addBlob(String columnName, byte[] value) { // 方法：向Builder中添加一个BLOB类型的列（字节数组形式）
      columns.add(BlobColumn.of(columnName, value)); // 创建BlobColumn并添加到列列表
      return this; // 返回Builder自身以支持链式调用
    }

    /**
     * Adds BLOB value as an element of Key with a ByteBuffer.
     *
     * @param columnName a column name to add
     * @param value a BLOB value to add
     * @return a builder object
     */
    public Builder addBlob(String columnName, ByteBuffer value) { // 方法：向Builder中添加一个BLOB类型的列（ByteBuffer形式）
      columns.add(BlobColumn.of(columnName, value)); // 创建BlobColumn并添加到列列表
      return this; // 返回Builder自身以支持链式调用
    }

    /**
     * Adds DATE value as an element of Key.
     *
     * @param columnName a column name to add
     * @param value a DATE value to add as LocalDate type
     * @return a builder object
     */
    public Builder addDate(String columnName, LocalDate value) { // 方法：向Builder中添加一个DATE类型的列
      columns.add(DateColumn.of(columnName, value)); // 创建DateColumn并添加到列列表
      return this; // 返回Builder自身以支持链式调用
    }

    /**
     * Adds TIME value as an element of Key.
     *
     * @param columnName a column name to add
     * @param value a TIME value to add as LocalTime type
     * @return a builder object
     */
    public Builder addTime(String columnName, LocalTime value) { // 方法：向Builder中添加一个TIME类型的列
      columns.add(TimeColumn.of(columnName, value)); // 创建TimeColumn并添加到列列表
      return this; // 返回Builder自身以支持链式调用
    }
    /**
     * Adds TIMESTAMP value as an element of Key.
     *
     * @param columnName a column name to add
     * @param value a TIMESTAMP value to add as LocalDateTime type
     * @return a builder object
     */
    public Builder addTimestamp(String columnName, LocalDateTime value) { // 方法：向Builder中添加一个TIMESTAMP类型的列
      columns.add(TimestampColumn.of(columnName, value)); // 创建TimestampColumn并添加到列列表
      return this; // 返回Builder自身以支持链式调用
    }

    /**
     * Adds TIMESTAMPTZ value as an element of Key.
     *
     * @param columnName a column name to add
     * @param value a TIMESTAMPTZ value to add as Instant type
     * @return a builder object
     */
    public Builder addTimestampTZ(String columnName, Instant value) { // 方法：向Builder中添加一个TIMESTAMPTZ类型的列
      columns.add(TimestampTZColumn.of(columnName, value)); // 创建TimestampTZColumn并添加到列列表
      return this; // 返回Builder自身以支持链式调用
    }

    /**
     * @param value a value to add
     * @return a builder object
     * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
     */

    @Deprecated
    public Builder add(Value<?> value) { // 方法：向Builder中添加一个Value对象，已废弃
      columns.add(ScalarDbUtils.toColumn(value)); // 将Value转换为Column并添加到列列表
      return this; // 返回Builder自身以支持链式调用
    }

    /**
     * @param values a list of values to add
     * @return a builder object
     * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
     */
    @Deprecated
    public Builder addAll(Collection<? extends Value<?>> values) { // 方法：向Builder中批量添加Value集合，已废弃
      values.stream().map(ScalarDbUtils::toColumn).forEach(columns::add); // 将Value流转换为Column流并添加到列列表
      return this; // 返回Builder自身以支持链式调用
    }

    /**
     * Adds a column as an element of Key.
     *
     * <p>This method is primarily for internal use. Breaking changes can and will be introduced to
     * this method. Users should not depend on it.
     *
     * @param column a column to add
     * @return a builder object
     */
    public Builder add(Column<?> column) { // 方法：向Builder中添加一个Column对象，主要供内部使用
      columns.add(column); // 直接将Column添加到列列表
      return this; // 返回Builder自身以支持链式调用
    }

    /**
     * Returns the current number of the elements of Key.
     *
     * @return the current number of the elements of Key
     */
    public int size() { // 方法：返回当前Builder中已添加的列数量
      return columns.size(); // 返回列列表的大小
    }

    public Key build() { // 方法：构建并返回Key对象
      return new Key(columns); // 使用当前列列表创建Key实例
    }
  }
}