package com.scalar.db.io;

import com.google.common.base.MoreObjects;
import com.google.common.collect.ComparisonChain;
import java.util.Objects;
import java.util.Optional;
import javax.annotation.Nullable;
import javax.annotation.concurrent.Immutable;

/** A {@code Column} for an INT type. */ // 表示这是一个用于INT类型的列实现，是scalardb框架中处理整数类型数据的核心类
@Immutable
public class IntColumn implements Column<Integer> { // IntColumn类：实现Column<Integer>接口，用于表示和操作数据库中的整数类型列，具有不可变特性

  private final String name; // 列名，标识该列在数据库表中的名称，不可变字段
  private final int value; // 列的实际整数值，存储该列持有的整数数据，不可变字段
  private final boolean hasNullValue; // 标识该列是否包含NULL值的标志位，用于区分有效值和NULL状态，不可变字段

  private IntColumn(String name, int value) { // 私有构造函数：创建包含指定名称和整数值的IntColumn实例，内部调用三参数构造函数并设置hasNullValue为false
    this(name, value, false); // 委托给三参数构造函数，表示该列包含有效值而非NULL
  }

  private IntColumn(String name) { // 私有构造函数：创建包含指定名称但值为NULL的IntColumn实例，内部调用三参数构造函数并设置hasNullValue为true
    this(name, 0, true); // 委托给三参数构造函数，value设为0（无实际意义），hasNullValue设为true表示NULL值
  }

  private IntColumn(String name, int value, boolean hasNullValue) { // 私有构造函数：IntColumn的核心构造函数，完整初始化所有字段，支持创建包含有效值或NULL值的列实例
    this.name = Objects.requireNonNull(name); // 初始化列名，使用Objects.requireNonNull确保name不为null，否则抛出NullPointerException
    this.value = value; // 初始化列的整数值
    this.hasNullValue = hasNullValue; // 初始化NULL值标志位，标识当前列是否持有NULL值
  }

  @Override
  public String getName() { // 实现Column接口方法：获取该列的名称
    return name; // 返回列名字段
  }

  @Override
  public Optional<Integer> getValue() { // 实现Column接口方法：获取列的值，使用Optional包装以安全处理NULL值情况
    if (hasNullValue) { // 检查是否为NULL值
      return Optional.empty(); // 如果是NULL值，返回空的Optional对象，表示没有值
    }
    return Optional.of(value); // 如果不是NULL值，返回包含value的Optional对象
  }

  @Override
  public int getIntValue() { // 实现Column接口方法：直接获取列的整数值，不进行NULL检查
    return value; // 返回存储的整数值，调用者需确保hasNullValue为false
  }

  @Override
  public IntColumn copyWith(String name) { // 实现Column接口方法：创建当前IntColumn的副本，使用新的列名
    return new IntColumn(name, value, hasNullValue); // 创建新的IntColumn实例，保留原有的value和hasNullValue，仅更换name
  }

  @Override
  public DataType getDataType() { // 实现Column接口方法：获取该列的数据类型
    return DataType.INT; // 返回DataType.INT枚举值，标识该列为整数类型
  }

  @Override
  public boolean hasNullValue() { // 实现Column接口方法：检查该列是否包含NULL值
    return hasNullValue; // 返回hasNullValue标志位
  }

  @Override
  @Nullable
  public Object getValueAsObject() { // 实现Column接口方法：将列值作为Object类型返回，用于泛型或反射场景
    if (hasNullValue) { // 检查是否为NULL值
      return null; // 如果是NULL值，返回null对象
    }
    return value; // 如果不是NULL值，返回整数值（自动装箱为Integer）
  }

  @Override
  public int compareTo(Column<Integer> o) { // 实现Comparable接口方法：比较两个IntColumn实例的顺序，用于排序
    return ComparisonChain.start() // 使用Guava的ComparisonChain构建比较链，实现多字段比较
        .compare(getName(), o.getName()) // 首先比较列名，按字典序排列
        .compareTrueFirst(hasNullValue(), o.hasNullValue()) // 然后比较NULL值状态，NULL值排在前面（true优先）
        .compare(getIntValue(), o.getIntValue()) // 最后比较整数值，按数值大小排列
        .result(); // 返回最终的比较结果（负数、0或正数）
  }

  @Override
  public boolean equals(Object o) { // 重写Object.equals方法：判断两个IntColumn实例是否相等
    if (this == o) { // 检查是否为同一个对象引用
      return true; // 如果是同一个对象，直接返回true
    }
    if (!(o instanceof IntColumn)) { // 检查对象是否为IntColumn类型
      return false; // 如果不是IntColumn类型，返回false
    }
    IntColumn intColumn = (IntColumn) o; // 将对象强制转换为IntColumn类型
    return value == intColumn.value // 比较整数值是否相等
        && hasNullValue == intColumn.hasNullValue // 比较NULL值标志位是否相等
        && Objects.equals(name, intColumn.name); // 比较列名是否相等（使用Objects.equals安全处理null）
  }

  @Override
  public int hashCode() { // 重写Object.hashCode方法：生成IntColumn实例的哈希码，用于HashMap和HashSet等集合
    return Objects.hash(name, value, hasNullValue); // 使用Objects.hash方法基于name、value和hasNullValue生成哈希码，确保equals为true的对象hashCode相同
  }

  @Override
  public void accept(ColumnVisitor visitor) { // 实现Column接口方法：接受访问者模式，允许外部访问者处理IntColumn
    visitor.visit(this); // 调用访问者的visit方法，将当前IntColumn实例传递给访问者处理
  }

  @Override
  public String toString() { // 重写Object.toString方法：生成IntColumn实例的字符串表示，用于调试和日志
    return MoreObjects.toStringHelper(this) // 使用Guava的MoreObjects构建toString字符串
        .add("name", name) // 添加列名字段
        .add("value", value) // 添加整数值字段
        .add("hasNullValue", hasNullValue) // 添加NULL值标志字段
        .toString(); // 生成最终的字符串表示
  }

  /**
   * Returns an Int column instance with the specified column name and value.
   *
   * @param columnName a column name
   * @param value a column value
   * @return an Int column instance with the specified column name and value
   */
  public static IntColumn of(String columnName, int value) { // 静态工厂方法：创建包含指定列名和整数值的IntColumn实例，推荐使用此方法而非构造函数
    return new IntColumn(columnName, value); // 调用私有构造函数创建IntColumn实例
  }

  /**
   * Returns an Int column instance with the specified column name and a null value.
   *
   * @param columnName a column name
   * @return an Int column instance with the specified column name and a null value
   */
  public static IntColumn ofNull(String columnName) { // 静态工厂方法：创建包含指定列名但值为NULL的IntColumn实例，推荐使用此方法而非构造函数
    return new IntColumn(columnName); // 调用私有构造函数创建NULL值的IntColumn实例
  }
}
