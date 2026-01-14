package com.scalar.db.io;

import com.google.common.base.MoreObjects;
import com.google.common.collect.ComparisonChain;
import com.scalar.db.common.CoreError;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.Objects;
import java.util.Optional;
import javax.annotation.Nullable;
import javax.annotation.concurrent.Immutable;

/**
 * A {@code Column} for a TIMESTAMPTZ type. It represents a date-time in the UTC time zone in the
 * ISO-8601 calendar system, such as 2017-06-19T16:15:30Z, and can be expressed with millisecond
 * precision.
 */
@Immutable
public class TimestampTZColumn implements Column<Instant> { // 表示带时区的时间戳列，用于存储UTC时区的日期时间值，具有毫秒精度，在scalardb框架中作为TIMESTAMPTZ数据类型的列实现
  /** The minimum TIMESTAMPTZ value is 1000-01-01T00:00:00.000Z */
  public static final Instant MIN_VALUE = // TIMESTAMPTZ类型的最小值，定义为1000年1月1日0时0分0秒UTC，用于验证时间戳是否在有效范围内
      LocalDateTime.of(1000, 1, 1, 0, 0).toInstant(ZoneOffset.UTC);
  /** The maximum TIMESTAMPTZ value is 9999-12-31T23:59:59.999Z */
  public static final Instant MAX_VALUE = // TIMESTAMPTZ类型的最大值，定义为9999年12月31日23时59分59.999秒UTC，用于验证时间戳是否在有效范围内
      LocalDateTime.of(9999, 12, 31, 23, 59, 59, 999_000_000).toInstant(ZoneOffset.UTC);
  /** The precision of a TIMESTAMPTZ is up to 1 millisecond. */
  public static final int FRACTIONAL_SECONDS_PRECISION_IN_NANOSECONDS = 1_000_000; // TIMESTAMPTZ类型的精度为毫秒级，用纳秒表示为1000000，用于验证时间戳精度是否符合要求

  private final String name; // 列名，标识该列在数据库表中的名称，不可变
  @Nullable private final Instant value; // 列值，存储UTC时区的Instant对象，可为null表示空值，不可变

  @SuppressWarnings("JavaInstantGetSecondsGetNano")
  private TimestampTZColumn(String name, @Nullable Instant value) { // 私有构造函数，创建TimestampTZColumn实例，验证时间戳值的有效性和精度
    if (value != null && (value.isBefore(MIN_VALUE) || value.isAfter(MAX_VALUE))) { // 如果值不为null且超出最小值或最大值范围，则抛出异常
      throw new IllegalArgumentException( // 抛出非法参数异常，提示时间戳值超出TIMESTAMPTZ类型的有效范围
          CoreError.OUT_OF_RANGE_COLUMN_VALUE_FOR_TIMESTAMPTZ.buildMessage(value));
    }
    if (value != null && value.getNano() % FRACTIONAL_SECONDS_PRECISION_IN_NANOSECONDS != 0) { // 如果值不为null且纳秒部分不是毫秒的整数倍，则抛出异常
      throw new IllegalArgumentException( // 抛出非法参数异常，提示TIMESTAMPTZ类型不支持亚毫秒精度
          CoreError.SUBMILLISECOND_PRECISION_NOT_SUPPORTED_FOR_TIMESTAMPTZ.buildMessage(value));
    }

    this.name = Objects.requireNonNull(name); // 设置列名，如果name为null则抛出NullPointerException
    this.value = value; // 设置列值，可以为null
  }

  @Override
  public String getName() { // 获取列名，实现Column接口的方法
    return name; // 返回列名
  }

  @Override
  public Optional<Instant> getValue() { // 获取列值的Optional包装，实现Column接口的方法，用于安全地处理可能为null的值
    return Optional.ofNullable(value); // 将可能为null的value包装成Optional返回
  }

  @Nullable
  @Override
  public Instant getTimestampTZValue() { // 获取带时区的时间戳值，直接返回Instant对象，可能为null
    return value; // 返回存储的Instant值
  }

  @Override
  public TimestampTZColumn copyWith(String name) { // 创建一个新列实例，使用指定的列名但保持相同的值，实现Column接口的方法
    return new TimestampTZColumn(name, value); // 返回新的TimestampTZColumn实例，列名更新为参数指定的name，值保持不变
  }

  @Override
  public DataType getDataType() { // 获取列的数据类型，实现Column接口的方法
    return DataType.TIMESTAMPTZ; // 返回TIMESTAMPTZ数据类型枚举值
  }

  @Override
  public boolean hasNullValue() { // 判断列值是否为null，实现Column接口的方法
    return value == null; // 返回true如果value为null，否则返回false
  }

  @Nullable
  @Override
  public Object getValueAsObject() { // 将列值作为Object返回，用于泛型场景，实现Column接口的方法
    return value; // 返回存储的Instant对象，可能为null
  }

  @Override
  public int compareTo(Column<Instant> o) { // 比较两个列的顺序，实现Comparable接口，用于排序操作
    return ComparisonChain.start() // 使用Guava的ComparisonChain进行链式比较
        .compare(getName(), o.getName()) // 首先比较列名，按字典序排序
        .compareTrueFirst(hasNullValue(), o.hasNullValue()) // 然后比较是否为null值，null值排在前面（true优先）
        .compare(value, o.getTimestampTZValue(), Comparator.nullsFirst(Comparator.naturalOrder())) // 最后比较实际值，null值排在前面，非null值按自然顺序排序
        .result(); // 返回比较结果，负数表示小于，0表示等于，正数表示大于
  }

  @Override
  public boolean equals(Object o) { // 判断对象是否相等，重写Object类的equals方法
    if (this == o) { // 如果是同一个对象引用，则相等
      return true; // 返回true
    }
    if (!(o instanceof TimestampTZColumn)) { // 如果对象不是TimestampTZColumn类型，则不相等
      return false; // 返回false
    }
    TimestampTZColumn that = (TimestampTZColumn) o; // 将对象强制转换为TimestampTZColumn类型
    return Objects.equals(name, that.name) && Objects.equals(value, that.value); // 比较列名和值是否都相等
  }

  @Override
  public int hashCode() { // 计算对象的哈希码，重写Object类的hashCode方法，用于HashMap等数据结构
    return Objects.hash(name, value); // 使用Objects.hash方法基于列名和值计算哈希码
  }

  @Override
  public void accept(ColumnVisitor visitor) { // 接受访问者模式的访问，实现Column接口的方法，用于遍历列类型
    visitor.visit(this); // 调用访问者的visit方法，将自身作为参数传入
  }

  @Override
  public String toString() { // 将对象转换为字符串表示，用于调试和日志输出
    return MoreObjects.toStringHelper(this).add("name", name).add("value", value).toString(); // 使用Guava的MoreObjects工具类生成包含列名和值的字符串
  }
  /**
   * Returns a TimestampTZ column instance with the specified column name and value.
   *
   * @param columnName a column name
   * @param value a column value
   * @return a TimestampTZ column instance with the specified column name and value
   */
  public static TimestampTZColumn of(String columnName, Instant value) { // 静态工厂方法，创建具有指定列名和值的TimestampTZColumn实例
    return new TimestampTZColumn(columnName, value); // 调用私有构造函数创建实例
  }

  /**
   * Returns a TimestampTZ column instance with the specified column name and a null value.
   *
   * @param columnName a column name
   * @return a TimestampTZ column instance with the specified column name and a null value
   */
  public static TimestampTZColumn ofNull(String columnName) { // 静态工厂方法，创建具有指定列名且值为null的TimestampTZColumn实例
    return new TimestampTZColumn(columnName, null); // 调用私有构造函数创建实例，值为null
  }
}