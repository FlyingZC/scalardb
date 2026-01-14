package com.scalar.db.io; // TimeColumn类所在的包路径，属于ScalarDB框架的I/O模块，用于处理数据库列数据的表示和操作

import com.google.common.base.MoreObjects; // 导入Google Guava的MoreObjects工具类，用于辅助实现toString方法
import com.google.common.collect.ComparisonChain; // 导入Google Guava的ComparisonChain工具类，用于实现链式比较逻辑
import com.scalar.db.common.CoreError; // 导入ScalarDB核心错误定义，用于构建和抛出特定类型的异常信息
import java.time.LocalTime; // 导入Java 8的LocalTime类，用于表示不带时区的时间，是TimeColumn存储的实际数据类型
import java.util.Comparator; // 导入Java比较器接口，用于自定义比较逻辑
import java.util.Objects; // 导入Java Objects工具类，用于对象相等性判断和哈希码计算
import java.util.Optional; // 导入Java Optional类，用于包装可能为null的值，提供更安全的空值处理方式
import javax.annotation.Nullable; // 导入Nullable注解，用于标记可能为null的字段、参数或返回值
import javax.annotation.concurrent.Immutable; // 导入Immutable注解，标记该类为不可变类，确保线程安全

/**
 * A {@code Column} for a TIME type. It represents a time without a time-zone in the ISO-8601
 * calendar system, such as 16:15:30, and can be expressed with microsecond precision.
 */ // TimeColumn类的JavaDoc文档，说明该类用于表示TIME类型的列，基于ISO-8601日历系统，支持微秒精度
@Immutable // 标注该类为不可变类，意味着所有字段都是final的，实例创建后状态不可改变，确保线程安全
public class TimeColumn implements Column<LocalTime> { // TimeColumn类定义，实现Column接口，泛型类型为LocalTime，是ScalarDB框架中用于表示时间类型列的核心类

  /** The minimum TIME value is 00:00:00.000000 */
  public static final LocalTime MIN_VALUE = LocalTime.of(0, 0, 0, 0); // TIME类型的最小值常量，表示一天的开始时间00:00:00.000000，使用LocalTime.of方法创建，纳秒部分设为0
  /** The maximum TIME value is 23:59:59.999999 */
  public static final LocalTime MAX_VALUE = LocalTime.of(23, 59, 59, 999_999_000); // TIME类型的最大值常量，表示一天的结束时间23:59:59.999999，纳秒部分设为999999000（即999999微秒）
  /** The precision of a TIME is up to 1 microsecond. */
  public static final int FRACTIONAL_SECONDS_PRECISION_IN_NANOSECONDS = 1_000; // TIME类型的精度常量，以纳秒为单位，值为1000纳秒即1微秒，用于验证时间值的精度是否符合要求

  private final String name; // 列名字段，使用final修饰确保不可变，存储该时间列在数据库表中的名称
  @Nullable private final LocalTime value; // 时间值字段，使用final修饰确保不可变，@Nullable注解表示该值可能为null，存储实际的时间数据

  @SuppressWarnings("JavaLocalTimeGetNano") // 抑制编译器警告，因为LocalTime.getNano()方法在某些检查工具中可能被标记为有问题，但在此处使用是合理的
  private TimeColumn(String name, @Nullable LocalTime value) { // 私有构造函数，创建TimeColumn实例，参数包括列名和时间值，使用工厂方法of()和ofNull()来创建实例
    if (value != null && value.getNano() % FRACTIONAL_SECONDS_PRECISION_IN_NANOSECONDS != 0) { // 检查时间值是否为null，如果不为null则验证其纳秒部分是否符合微秒精度要求（必须是1000的整数倍）
      throw new IllegalArgumentException( // 如果时间值的纳秒部分不是1000的整数倍，抛出IllegalArgumentException异常，表示不支持亚微秒精度
          CoreError.SUBMICROSECOND_PRECISION_NOT_SUPPORTED_FOR_TIME.buildMessage(value)); // 使用CoreError构建详细的错误消息，包含不支持的时间值信息
    } // 条件判断结束

    this.name = Objects.requireNonNull(name); // 使用Objects.requireNonNull验证列名不为null，如果为null则抛出NullPointerException，确保列名的有效性
    this.value = value; // 将时间值赋值给实例字段，value可能为null，表示该列的值为NULL
  } // 构造函数结束

  @Override // 重写接口方法
  public String getName() { // 获取列名的方法，实现Column接口的getName方法
    return name; // 返回该时间列的名称
  } // getName方法结束

  @Override // 重写接口方法
  public Optional<LocalTime> getValue() { // 获取列值的方法，返回Optional包装的LocalTime，实现Column接口的getValue方法
    return Optional.ofNullable(value); // 使用Optional.ofNullable方法包装value，如果value为null则返回Optional.empty()，否则返回Optional.of(value)
  } // getValue方法结束

  @Nullable // 标注返回值可能为null
  @Override // 重写接口方法
  public LocalTime getTimeValue() { // 获取时间值的方法，直接返回LocalTime类型，可能为null，实现Column接口的getTimeValue方法
    return value; // 返回该时间列的值，可能为null
  } // getTimeValue方法结束

  @Override // 重写接口方法
  public TimeColumn copyWith(String name) { // 复制并创建新TimeColumn实例的方法，使用新的列名，实现Column接口的copyWith方法
    return new TimeColumn(name, value); // 创建并返回一个新的TimeColumn实例，使用传入的新列名和当前实例的时间值
  } // copyWith方法结束

  @Override // 重写接口方法
  public DataType getDataType() { // 获取数据类型的方法，实现Column接口的getDataType方法
    return DataType.TIME; // 返回DataType.TIME枚举值，表示该列的数据类型为TIME
  } // getDataType方法结束

  @Override // 重写接口方法
  public boolean hasNullValue() { // 判断列值是否为null的方法，实现Column接口的hasNullValue方法
    return value == null; // 返回value是否为null的布尔结果，true表示值为NULL，false表示值不为NULL
  } // hasNullValue方法结束

  @Nullable // 标注返回值可能为null
  @Override // 重写接口方法
  public Object getValueAsObject() { // 获取列值作为Object的方法，实现Column接口的getValueAsObject方法
    return value; // 返回value作为Object类型，可能为null，用于通用场景下的值获取
  } // getValueAsObject方法结束

  @Override // 重写接口方法
  public int compareTo(Column<LocalTime> o) { // 比较两个TimeColumn实例的方法，实现Comparable接口的compareTo方法
    return ComparisonChain.start() // 使用ComparisonChain开始链式比较，提供流畅的比较逻辑
        .compare(getName(), o.getName()) // 首先比较列名，使用字符串的自然顺序
        .compareTrueFirst(hasNullValue(), o.hasNullValue()) // 然后比较是否为null值，null值排在前面（compareTrueFirst表示true排在前面）
        .compare(value, o.getTimeValue(), Comparator.nullsFirst(Comparator.naturalOrder())) // 最后比较时间值，使用nullsFirst比较器将null值排在前面，非null值使用自然顺序
        .result(); // 返回最终的比较结果，负数表示小于，0表示相等，正数表示大于
  } // compareTo方法结束

  @Override // 重写Object类的equals方法
  public boolean equals(Object o) { // 判断两个TimeColumn实例是否相等的方法
    if (this == o) { // 首先判断是否为同一个对象引用
      return true; // 如果是同一个引用，直接返回true
    } // 条件判断结束
    if (!(o instanceof TimeColumn)) { // 判断o是否为TimeColumn类型的实例
      return false; // 如果不是TimeColumn类型，返回false
    } // 条件判断结束
    TimeColumn that = (TimeColumn) o; // 将o强制转换为TimeColumn类型
    return Objects.equals(name, that.name) && Objects.equals(value, that.value); // 使用Objects.equals比较列名和时间值是否都相等，两个条件都满足才返回true
  } // equals方法结束

  @Override // 重写Object类的hashCode方法
  public int hashCode() { // 计算TimeColumn实例哈希码的方法
    return Objects.hash(name, value); // 使用Objects.hash方法基于列名和时间值计算哈希码，确保equals相等的对象hashCode也相等
  } // hashCode方法结束

  @Override // 重写接口方法
  public void accept(ColumnVisitor visitor) { // 接受访问者模式的方法，实现Column接口的accept方法
    visitor.visit(this); // 调用访问者的visit方法，将当前TimeColumn实例传递给访问者处理
  } // accept方法结束

  @Override // 重写Object类的toString方法
  public String toString() { // 将TimeColumn实例转换为字符串的方法，用于调试和日志输出
    return MoreObjects.toStringHelper(this).add("name", name).add("value", value).toString(); // 使用MoreObjects.toStringHelper构建字符串，包含列名和时间值信息
  } // toString方法结束
  /**
   * Returns a Time column instance with the specified column name and value.
   *
   * @param columnName a column name
   * @param value a column value
   * @return a Time column instance with the specified column name and value
   */ // 工厂方法of()的JavaDoc文档，说明该方法用于创建具有指定列名和时间值的TimeColumn实例
  public static TimeColumn of(String columnName, LocalTime value) { // 静态工厂方法，创建具有指定列名和非null时间值的TimeColumn实例
    return new TimeColumn(columnName, value); // 调用私有构造函数创建并返回TimeColumn实例
  } // of方法结束

  /**
   * Returns a Time column instance with the specified column name and a null value.
   *
   * @param columnName a column name
   * @return a Time column instance with the specified column name and a null value
   */ // 工厂方法ofNull()的JavaDoc文档，说明该方法用于创建具有指定列名和null值的TimeColumn实例
  public static TimeColumn ofNull(String columnName) { // 静态工厂方法，创建具有指定列名和null值的TimeColumn实例
    return new TimeColumn(columnName, null); // 调用私有构造函数创建并返回TimeColumn实例，value参数传入null
  } // ofNull方法结束
} // TimeColumn类定义结束
