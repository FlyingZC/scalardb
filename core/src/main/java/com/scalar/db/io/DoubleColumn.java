package com.scalar.db.io;

import com.google.common.base.MoreObjects;
import com.google.common.collect.ComparisonChain;
import java.util.Objects;
import java.util.Optional;
import javax.annotation.Nullable;
import javax.annotation.concurrent.Immutable;

/** A {@code Column} for an DOUBLE type. */ // 表示这是用于DOUBLE类型的Column实现类，用于存储双精度浮点数类型的列数据
@Immutable // 标记该类为不可变类，确保线程安全，一旦创建后其状态不能被修改
public class DoubleColumn implements Column<Double> { // 实现Column接口，泛型类型为Double，表示该列存储的是Java的Double类型值

  private final String name; // 列名，用于标识该列的名称，在数据库操作中用于定位具体的列
  private final double value; // 列的实际double值，存储双精度浮点数数据
  private final boolean hasNullValue; // 标记该列是否为NULL值的布尔标志，true表示该列值为NULL，false表示有实际值

  private DoubleColumn(String name, double value) { // 私有构造函数，用于创建包含实际值的DoubleColumn实例
    this(name, value, false); // 调用三参数构造函数，hasNullValue设为false表示该列有实际值
  }

  private DoubleColumn(String name) { // 私有构造函数，用于创建NULL值的DoubleColumn实例
    this(name, 0.0, true); // 调用三参数构造函数，value设为0.0（无实际意义），hasNullValue设为true表示该列为NULL
  }

  private DoubleColumn(String name, double value, boolean hasNullValue) { // 私有构造函数，完整的构造函数，用于创建任意状态的DoubleColumn实例
    this.name = Objects.requireNonNull(name); // 初始化列名，使用Objects.requireNonNull确保name不为null，否则抛出NullPointerException
    this.value = value; // 初始化列值
    this.hasNullValue = hasNullValue; // 初始化NULL值标记
  }

  @Override
  public String getName() { // 获取列名的方法，实现Column接口
    return name; // 返回该列的名称
  }

  @Override
  public Optional<Double> getValue() { // 获取列值的方法，返回Optional包装的Double值，实现Column接口
    if (hasNullValue) { // 判断该列是否为NULL值
      return Optional.empty(); // 如果是NULL值，返回空的Optional对象
    }
    return Optional.of(value); // 如果不是NULL值，返回包含实际值的Optional对象
  }

  @Override
  public double getDoubleValue() { // 获取double类型值的方法，直接返回原始double值，实现Column接口
    return value; // 返回该列存储的double值，注意如果hasNullValue为true时返回的值无意义
  }

  @Override
  public DoubleColumn copyWith(String name) { // 创建副本的方法，使用新的列名创建一个新的DoubleColumn实例，实现Column接口
    return new DoubleColumn(name, value, hasNullValue); // 返回一个新的DoubleColumn实例，列名为传入的name，value和hasNullValue保持不变
  }

  @Override
  public DataType getDataType() { // 获取数据类型的方法，返回该列的数据类型，实现Column接口
    return DataType.DOUBLE; // 返回DataType枚举中的DOUBLE类型，表示该列存储的是双精度浮点数
  }

  @Override
  public boolean hasNullValue() { // 判断是否为NULL值的方法，实现Column接口
    return hasNullValue; // 返回hasNullValue标志，true表示该列值为NULL
  }

  @Override
  @Nullable
  public Object getValueAsObject() { // 以Object形式获取列值的方法，用于泛型场景，实现Column接口
    if (hasNullValue) { // 判断该列是否为NULL值
      return null; // 如果是NULL值，返回null对象
    }
    return value; // 如果不是NULL值，返回实际值（会被自动装箱为Double对象）
  }

  @Override
  public int compareTo(Column<Double> o) { // 比较方法，用于对列进行排序，实现Comparable接口
    return ComparisonChain.start() // 使用Guava的ComparisonChain进行链式比较
        .compare(getName(), o.getName()) // 首先比较列名，按字典序排序
        .compareTrueFirst(hasNullValue(), o.hasNullValue()) // 然后比较NULL值标记，true（有NULL值）排在前面
        .compare(getDoubleValue(), o.getDoubleValue()) // 最后比较实际的double值
        .result(); // 返回最终的比较结果（-1、0或1）
  }

  @Override
  public boolean equals(Object o) { // 判断对象是否相等的方法，实现Object类的equals方法
    if (this == o) { // 判断是否为同一个对象引用
      return true; // 如果是同一个对象，直接返回true
    }
    if (!(o instanceof DoubleColumn)) { // 判断传入对象是否为DoubleColumn类型
      return false; // 如果不是DoubleColumn类型，返回false
    }
    DoubleColumn that = (DoubleColumn) o; // 将传入对象强制转换为DoubleColumn类型
    return Double.compare(that.value, value) == 0 // 比较两个DoubleColumn的value值是否相等，使用Double.compare避免浮点数精度问题
        && hasNullValue == that.hasNullValue // 比较hasNullValue标志是否相等
        && Objects.equals(name, that.name); // 比较name是否相等
  }

  @Override
  public int hashCode() { // 计算哈希值的方法，实现Object类的hashCode方法，用于HashMap等数据结构
    return Objects.hash(name, value, hasNullValue); // 使用Objects.hash方法基于name、value和hasNullValue计算哈希值
  }

  @Override
  public void accept(ColumnVisitor visitor) { // 访问者模式方法，接受ColumnVisitor访问者，实现Column接口
    visitor.visit(this); // 调用访问者的visit方法，将当前DoubleColumn对象传递给访问者进行处理
  }

  @Override
  public String toString() { // 转换为字符串的方法，实现Object类的toString方法，用于调试和日志输出
    return MoreObjects.toStringHelper(this) // 使用Guava的MoreObjects工具类构建字符串
        .add("name", name) // 添加name字段到字符串
        .add("value", value) // 添加value字段到字符串
        .add("hasNullValue", hasNullValue) // 添加hasNullValue字段到字符串
        .toString(); // 生成最终的字符串表示
  }

  /**
   * Returns a Double column instance with the specified column name and value.
   *
   * @param columnName a column name
   * @param value a column value
   * @return a Double column instance with the specified column name and value
   */ // 工厂方法，用于创建包含实际值的DoubleColumn实例
  public static DoubleColumn of(String columnName, double value) { // 静态工厂方法，创建包含指定列名和值的DoubleColumn
    return new DoubleColumn(columnName, value); // 调用私有构造函数创建并返回DoubleColumn实例
  }

  /**
   * Returns a Double column instance with the specified column name and a null value.
   *
   * @param columnName a column name
   * @return a Double column instance with the specified column name and a null value
   */ // 工厂方法，用于创建NULL值的DoubleColumn实例
  public static DoubleColumn ofNull(String columnName) { // 静态工厂方法，创建包含指定列名但值为NULL的DoubleColumn
    return new DoubleColumn(columnName); // 调用私有构造函数创建并返回DoubleColumn实例
  }
}