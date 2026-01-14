package com.scalar.db.io; // 包声明，定义该类在scalardb框架中的位置

import com.google.common.base.MoreObjects; // 导入Google Guava库的MoreObjects工具类，用于辅助toString方法实现
import com.google.common.collect.ComparisonChain; // 导入Google Guava库的ComparisonChain工具类，用于简化compareTo方法的实现
import com.scalar.db.common.CoreError; // 导入scalardb核心错误枚举，用于定义标准化的错误消息
import java.time.LocalDateTime; // 导入Java 8的LocalDateTime类，用于表示不带时区的日期时间
import java.util.Comparator; // 导入Java比较器接口，用于自定义比较逻辑
import java.util.Objects; // 导入Java Objects工具类，用于equals和hashCode方法的实现
import java.util.Optional; // 导入Java 8的Optional类，用于可能为空的值的包装
import javax.annotation.Nullable; // 导入javax注解，用于标记可能为null的字段或方法返回值
import javax.annotation.concurrent.Immutable; // 导入javax注解，标记该类为不可变类，保证线程安全

/**
 * A {@code Column} for a TIMESTAMP type. It represents a date-time without a time-zone in the
 * ISO-8601 calendar system, such as 2017-06-19T16:15:30, and can be expressed with millisecond
 * precision.
 */ // 类级别的JavaDoc注释，说明该类是TIMESTAMP类型的列实现，表示ISO-8601日历系统中不带时区的日期时间，精度可达毫秒
@Immutable // 标记该类为不可变类，确保实例创建后状态不可变，提供线程安全保证
public class TimestampColumn implements Column<LocalDateTime> { // TimestampColumn类实现Column接口，专门处理TIMESTAMP类型的数据，采用不可变设计模式，保证在分布式事务环境中的数据一致性
  /** The minimum TIMESTAMP value is 1000-01-01T00:00:00.000 */ // 常量注释：定义TIMESTAMP类型的最小值
  public static final LocalDateTime MIN_VALUE = LocalDateTime.of(1000, 1, 1, 0, 0); // 定义TIMESTAMP列的最小值，设置为1000年1月1日，防止过早日期导致兼容性问题
  /** The maximum TIMESTAMP value is 9999-12-31T23:59:59.999 */ // 常量注释：定义TIMESTAMP类型的最大值
  public static final LocalDateTime MAX_VALUE =
      LocalDateTime.of(9999, 12, 31, 23, 59, 59, 999_000_000); // 定义TIMESTAMP列的最大值，设置为9999年12月31日的最后一毫秒，999_000_000纳秒等于999毫秒
  /** The precision of a TIMESTAMP is up to 1 millisecond. */ // 常量注释：定义TIMESTAMP类型的精度
  public static final int FRACTIONAL_SECONDS_PRECISION_IN_NANOSECONDS = 1_000_000; // 定义TIMESTAMP列的精度为1毫秒，用纳秒表示为1,000,000纳秒，用于验证时间戳的精度是否符合要求

  private final String name; // 列名，使用final修饰确保不可变，标识该列在数据库表中的名称
  @Nullable private final LocalDateTime value; // 列值，使用final修饰确保不可变，@Nullable注解表示该值可以为null，存储实际的LocalDateTime时间对象

  @SuppressWarnings("JavaLocalDateTimeGetNano") // 抑制编译器警告，因为getNano()方法在Java 9+才有更好的实现，这里使用Java 8的getNano()方法
  private TimestampColumn(String name, @Nullable LocalDateTime value) { // 私有构造函数，强制使用工厂方法of()和ofNull()创建实例，确保值在创建时就被验证
    if (value != null && (value.isBefore(MIN_VALUE) || value.isAfter(MAX_VALUE))) { // 验证时间值是否在允许的范围内，如果值不为null且小于最小值或大于最大值则抛出异常
      throw new IllegalArgumentException(
          CoreError.OUT_OF_RANGE_COLUMN_VALUE_FOR_TIMESTAMP.buildMessage(value)); // 抛出非法参数异常，使用scalardb标准错误消息格式，提示时间值超出允许范围
    } // if语句结束
    if (value != null && value.getNano() % FRACTIONAL_SECONDS_PRECISION_IN_NANOSECONDS != 0) { // 验证时间值的精度是否为毫秒级别，如果纳秒部分不能被1,000,000整除则说明精度高于毫秒
      throw new IllegalArgumentException(
          CoreError.SUBMILLISECOND_PRECISION_NOT_SUPPORTED_FOR_TIMESTAMP.buildMessage(value)); // 抛出非法参数异常，使用scalardb标准错误消息格式，提示不支持毫秒以下精度
    } // if语句结束

    this.name = Objects.requireNonNull(name); // 使用Objects.requireNonNull验证列名不为null，如果为null则抛出NullPointerException
    this.value = value; // 将验证后的时间值赋给成员变量，value可以为null表示该列为NULL值
  } // 构造函数结束

  @Override // 重写Column接口的方法
  public String getName() { // 获取列名的方法，返回该列在数据库表中的名称
    return name; // 返回成员变量name的值
  } // getName方法结束

  @Override // 重写Column接口的方法
  public Optional<LocalDateTime> getValue() { // 获取列值的方法，返回Optional包装的LocalDateTime对象，优雅地处理null值情况
    return Optional.ofNullable(value); // 使用Optional.ofNullable方法包装value，如果value为null则返回Optional.empty()
  } // getValue方法结束

  @Nullable // 注解标记该方法返回值可能为null
  @Override // 重写Column接口的方法
  public LocalDateTime getTimestampValue() { // 获取时间戳值的方法，直接返回LocalDateTime对象，可能为null
    return value; // 返回成员变量value的值，可能为null
  } // getTimestampValue方法结束

  @Override // 重写Column接口的方法
  public TimestampColumn copyWith(String name) { // 创建新列的方法，使用指定的列名复制当前列的值，实现不可变对象的创建模式
    return new TimestampColumn(name, value); // 创建新的TimestampColumn实例，使用新的列名但保留原有的时间值
  } // copyWith方法结束

  @Override // 重写Column接口的方法
  public DataType getDataType() { // 获取数据类型的方法，返回该列的数据类型枚举值
    return DataType.TIMESTAMP; // 返回DataType.TIMESTAMP枚举值，标识该列为TIMESTAMP类型
  } // getDataType方法结束

  @Override // 重写Column接口的方法
  public boolean hasNullValue() { // 判断列值是否为null的方法，用于快速检查该列是否存储NULL值
    return value == null; // 直接比较value是否为null，返回布尔结果
  } // hasNullValue方法结束

  @Nullable // 注解标记该方法返回值可能为null
  @Override // 重写Column接口的方法
  public Object getValueAsObject() { // 获取列值作为Object的方法，用于泛型或反射场景下的值访问
    return value; // 返回成员变量value的值，可能为null
  } // getValueAsObject方法结束

  @Override // 重写Column接口的方法，实现Comparable接口
  public int compareTo(Column<LocalDateTime> o) { // 比较方法，用于对列进行排序，先比较列名，再比较null状态，最后比较时间值
    return ComparisonChain.start() // 使用Guava的ComparisonChain开始比较链，简化多字段比较逻辑
        .compare(getName(), o.getName()) // 首先比较列名，确保相同列名的记录在一起
        .compareTrueFirst(hasNullValue(), o.hasNullValue()) // 然后比较null状态，true（有null值）排在前面
        .compare(value, o.getTimestampValue(), Comparator.nullsFirst(Comparator.naturalOrder())) // 最后比较时间值，null值排在前面，非null值按自然顺序排序
        .result(); // 返回比较结果，负数表示小于，0表示相等，正数表示大于
  } // compareTo方法结束

  @Override // 重写Object类的equals方法
  public boolean equals(Object o) { // 判断两个TimestampColumn对象是否相等的方法
    if (this == o) { // 首先检查是否为同一个对象的引用
      return true; // 如果是同一个对象引用，直接返回true
    } // if语句结束
    if (!(o instanceof TimestampColumn)) { // 检查传入对象是否为TimestampColumn类型
      return false; // 如果不是TimestampColumn类型，返回false
    } // if语句结束
    TimestampColumn that = (TimestampColumn) o; // 将传入对象强制转换为TimestampColumn类型
    return Objects.equals(name, that.name) && Objects.equals(value, that.value); // 使用Objects.equals比较列名和值，确保null值也能正确比较
  } // equals方法结束

  @Override // 重写Object类的hashCode方法
  public int hashCode() { // 计算对象哈希值的方法，用于HashMap等数据结构
    return Objects.hash(name, value); // 使用Objects.hash方法基于列名和值生成哈希码，确保equals相等的对象hashCode也相等
  } // hashCode方法结束

  @Override // 重写Column接口的方法
  public void accept(ColumnVisitor visitor) { // 访问者模式方法，允许外部访问者处理该列对象
    visitor.visit(this); // 调用访问者的visit方法，将当前TimestampColumn对象传递给访问者处理
  } // accept方法结束

  @Override // 重写Object类的toString方法
  public String toString() { // 将对象转换为字符串的方法，用于调试和日志输出
    return MoreObjects.toStringHelper(this).add("name", name).add("value", value).toString(); // 使用Guava的MoreObjects工具类构建字符串，包含列名和值信息
  } // toString方法结束
  /**
   * Returns a Timestamp column instance with the specified column name and value.
   *
   * @param columnName a column name
   * @param value a column value
   * @return a Timestamp column instance with the specified column name and value
   */ // 工厂方法的JavaDoc注释，说明该方法的功能、参数和返回值
  public static TimestampColumn of(String columnName, LocalDateTime value) { // 静态工厂方法，创建具有指定列名和非null值的TimestampColumn实例
    return new TimestampColumn(columnName, value); // 调用私有构造函数创建实例，传入列名和时间值
  } // of方法结束

  /**
   * Returns a Timestamp column instance with the specified column name and a null value.
   *
   * @param columnName a column name
   * @return a Timestamp column instance with the specified column name and a null value
   */ // 工厂方法的JavaDoc注释，说明该方法的功能、参数和返回值
  public static TimestampColumn ofNull(String columnName) { // 静态工厂方法，创建具有指定列名且值为null的TimestampColumn实例
    return new TimestampColumn(columnName, null); // 调用私有构造函数创建实例，传入列名和null值
  } // ofNull方法结束
} // TimestampColumn类定义结束