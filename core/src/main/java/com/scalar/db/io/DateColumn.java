package com.scalar.db.io;

import com.google.common.base.MoreObjects;
import com.google.common.collect.ComparisonChain;
import com.scalar.db.common.CoreError;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.Objects;
import java.util.Optional;
import javax.annotation.Nullable;
import javax.annotation.concurrent.Immutable;

/**
 * A {@code Column} for a DATE type. It represents a date without a time-zone in the ISO-8601
 * calendar system, such as 2007-12-03
 */
@Immutable
public class DateColumn implements Column<LocalDate> { // 日期列类，用于表示DATE类型的列，实现Column接口，持有LocalDate类型的值，属于ScalarDB框架的IO模块，用于数据序列化和反序列化，采用不可变设计模式确保线程安全
  /** The minimum DATE value is 1000-01-01 */
  public static final LocalDate MIN_VALUE = LocalDate.of(1000, 1, 1); // 日期列允许的最小值常量，设定为1000年1月1日，用于边界验证
  /** The maximum DATE value is 9999-12-31 */
  public static final LocalDate MAX_VALUE = LocalDate.of(9999, 12, 31); // 日期列允许的最大值常量，设定为9999年12月31日，用于边界验证

  private final String name; // 列名，唯一标识该列，用于在数据库表中定位列
  @Nullable private final LocalDate value; // 日期值，可为null，存储实际的日期数据，使用@Nullable注解明确表示可为空

  private DateColumn(String name, @Nullable LocalDate value) { // 私有构造函数，通过工厂方法创建实例，确保值在创建时进行验证
    if (value != null && (value.isBefore(MIN_VALUE) || value.isAfter(MAX_VALUE))) { // 检查日期值是否超出允许范围，非null时才进行验证
      throw new IllegalArgumentException( // 抛出非法参数异常，阻止创建超出范围的日期列
          CoreError.OUT_OF_RANGE_COLUMN_VALUE_FOR_DATE.buildMessage(value)); // 使用ScalarDB核心错误机制构建错误消息，包含具体的错误值
    }

    this.name = Objects.requireNonNull(name); // 设置列名，确保不为null，否则抛出NullPointerException
    this.value = value; // 设置日期值，可为null
  }

  @Override
  public String getName() { // 获取列名方法，实现Column接口
    return name; // 返回列名
  }

  @Override
  public Optional<LocalDate> getValue() { // 获取日期值方法，返回Optional包装，实现Column接口
    return Optional.ofNullable(value); // 将可能为null的值包装成Optional，避免空指针异常
  }

  @Nullable
  @Override
  public LocalDate getDateValue() { // 获取原始日期值方法，可能返回null，实现Column接口
    return value; // 直接返回日期值，可能为null
  }

  @Override
  public DateColumn copyWith(String name) { // 复制并创建新列方法，使用新的列名，实现Column接口
    return new DateColumn(name, value); // 创建新的DateColumn实例，保持原值但使用新列名
  }

  @Override
  public DataType getDataType() { // 获取数据类型方法，实现Column接口
    return DataType.DATE; // 返回DATE类型枚举值，标识该列的数据类型为日期
  }

  @Override
  public boolean hasNullValue() { // 检查值是否为null方法，实现Column接口
    return value == null; // 返回true如果值为null，否则返回false
  }

  @Nullable
  @Override
  public Object getValueAsObject() { // 以Object形式获取值方法，实现Column接口
    return value; // 将LocalDate值作为Object返回，用于通用处理场景
  }

  @Override
  public int compareTo(Column<LocalDate> o) { // 比较方法，实现Comparable接口，用于排序
    return ComparisonChain.start() // 启动Guava的比较链，支持链式比较
        .compare(getName(), o.getName()) // 首先比较列名，确保按列名排序
        .compareTrueFirst(hasNullValue(), o.hasNullValue()) // 然后比较null值，true（有null值）排在前面
        .compare(value, o.getDateValue(), Comparator.nullsFirst(Comparator.naturalOrder())) // 最后比较日期值，null排在最前，非null按自然顺序
        .result(); // 返回最终的比较结果
  }

  @Override
  public boolean equals(Object o) { // 相等性判断方法，实现Object类的方法
    if (this == o) { // 检查是否为同一对象引用
      return true; // 同一对象则相等
    }
    if (!(o instanceof DateColumn)) { // 检查对象是否为DateColumn类型
      return false; // 类型不同则不相等
    }
    DateColumn that = (DateColumn) o; // 类型转换
    return Objects.equals(name, that.name) && Objects.equals(value, that.value); // 比较列名和值是否都相等
  }

  @Override
  public int hashCode() { // 哈希码计算方法，实现Object类的方法
    return Objects.hash(name, value); // 使用列名和值计算哈希码
  }

  @Override
  public void accept(ColumnVisitor visitor) { // 访问者模式方法，实现Column接口
    visitor.visit(this); // 调用访问者的visit方法，将自身传入，实现类型安全的访问
  }

  @Override
  public String toString() { // 字符串表示方法，实现Object类的方法
    return MoreObjects.toStringHelper(this).add("name", name).add("value", value).toString(); // 使用Guava的MoreObjects工具类构建字符串，包含列名和值
  }
  /**
   * Returns a Date column instance with the specified column name and value.
   *
   * @param columnName a column name
   * @param value a column value
   * @return a Date column instance with the specified column name and value
   */
  public static DateColumn of(String columnName, LocalDate value) { // 静态工厂方法，创建包含指定列名和日期值的DateColumn实例
    return new DateColumn(columnName, value); // 调用私有构造函数创建实例
  }

  /**
   * Returns a Date column instance with the specified column name and a null value.
   *
   * @param columnName a column name
   * @return a Date column instance with the specified column name and a null value
   */
  public static DateColumn ofNull(String columnName) { // 静态工厂方法，创建包含指定列名但值为null的DateColumn实例
    return new DateColumn(columnName, null); // 调用私有构造函数创建实例，值为null
  }
}
