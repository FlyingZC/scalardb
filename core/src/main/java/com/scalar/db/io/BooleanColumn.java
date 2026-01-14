package com.scalar.db.io;

import com.google.common.base.MoreObjects;
import com.google.common.collect.ComparisonChain;
import java.util.Objects;
import java.util.Optional;
import javax.annotation.Nullable;
import javax.annotation.concurrent.Immutable;

/** A {@code Column} for a BOOLEAN type. */ // 表示一个BOOLEAN类型的列实现类，用于在ScalarDB中处理布尔类型的数据列
@Immutable
public class BooleanColumn implements Column<Boolean> { // 布尔类型的列类，实现Column接口，支持不可变对象设计模式，用于存储和操作布尔值数据

  private final String name; // 列名，标识该列在表中的名称，不可变字段
  private final boolean value; // 布尔值，存储该列的实际布尔数据，不可变字段
  private final boolean hasNullValue; // 标识该列是否为NULL值的标志位，true表示值为NULL，false表示有实际值

  private BooleanColumn(String name, boolean value) { // 私有构造函数，创建具有指定名称和布尔值的列实例
    this(name, value, false); // 调用完整构造函数，设置hasNullValue为false表示非NULL值
  }

  private BooleanColumn(String name) { // 私有构造函数，创建具有指定名称但值为NULL的列实例
    this(name, false, true); // 调用完整构造函数，设置hasNullValue为true表示值为NULL
  }

  private BooleanColumn(String name, boolean value, boolean hasNullValue) { // 完整的私有构造函数，创建具有所有属性的列实例
    this.name = Objects.requireNonNull(name); // 验证列名不为null，否则抛出NullPointerException
    this.value = value; // 设置布尔值
    this.hasNullValue = hasNullValue; // 设置是否为NULL值的标志
  }

  @Override
  public String getName() { // 获取列名的方法，实现Column接口
    return name; // 返回列名字段
  }

  @Override
  public Optional<Boolean> getValue() { // 获取列值的方法，返回Optional包装的布尔值，实现Column接口
    if (hasNullValue) { // 检查是否为NULL值
      return Optional.empty(); // 如果是NULL值，返回空的Optional对象
    }
    return Optional.of(value); // 如果不是NULL值，返回包含布尔值的Optional对象
  }

  @Override
  public boolean getBooleanValue() { // 获取布尔值的方法，直接返回布尔类型值，实现Column接口
    return value; // 返回存储的布尔值
  }

  @Override
  public BooleanColumn copyWith(String name) { // 创建列的副本并使用新名称的方法，实现Column接口
    return new BooleanColumn(name, value, hasNullValue); // 返回一个新的BooleanColumn实例，使用新名称但保持相同的值
  }

  @Override
  public DataType getDataType() { // 获取数据类型的方法，实现Column接口
    return DataType.BOOLEAN; // 返回布尔类型枚举值
  }

  @Override
  public boolean hasNullValue() { // 检查列值是否为NULL的方法，实现Column接口
    return hasNullValue; // 返回NULL值标志位
  }

  @Override
  @Nullable
  public Object getValueAsObject() { // 将列值转换为Object类型的方法，实现Column接口
    if (hasNullValue) { // 检查是否为NULL值
      return null; // 如果是NULL值，返回null对象
    }
    return value; // 如果不是NULL值，返回布尔值对象
  }

  @Override
  public int compareTo(Column<Boolean> o) { // 比较两个列的方法，实现Comparable接口，用于排序
    return ComparisonChain.start() // 使用Guava的ComparisonChain进行链式比较
        .compare(getName(), o.getName()) // 首先比较列名
        .compareTrueFirst(hasNullValue(), o.hasNullValue()) // 然后比较是否为NULL值，NULL值排在前面
        .compareFalseFirst(getBooleanValue(), o.getBooleanValue()) // 最后比较布尔值，false排在前面
        .result(); // 返回比较结果
  }

  @Override
  public boolean equals(Object o) { // 判断对象是否相等的方法，覆盖Object类的equals方法
    if (this == o) { // 检查是否是同一个对象引用
      return true; // 如果是同一个引用，直接返回true
    }
    if (!(o instanceof BooleanColumn)) { // 检查对象是否是BooleanColumn类型
      return false; // 如果不是，返回false
    }
    BooleanColumn column = (BooleanColumn) o; // 将对象转换为BooleanColumn类型
    return value == column.value // 比较布尔值是否相等
        && hasNullValue == column.hasNullValue // 比较NULL值标志是否相等
        && Objects.equals(name, column.name); // 比较列名是否相等（使用Objects.equals处理null情况）
  }

  @Override
  public int hashCode() { // 计算对象哈希值的方法，覆盖Object类的hashCode方法
    return Objects.hash(name, value, hasNullValue); // 使用Objects.hash方法基于所有字段计算哈希值
  }

  @Override
  public void accept(ColumnVisitor visitor) { // 接受访问者模式的方法，实现Column接口
    visitor.visit(this); // 调用访问者的visit方法，将当前对象传递给访问者
  }

  @Override
  public String toString() { // 将对象转换为字符串的方法，覆盖Object类的toString方法
    return MoreObjects.toStringHelper(this) // 使用Guava的MoreObjects构建字符串
        .add("name", name) // 添加列名
        .add("value", value) // 添加布尔值
        .add("hasNullValue", hasNullValue) // 添加NULL值标志
        .toString(); // 返回构建的字符串
  }

  /**
   * Returns a Boolean column instance with the specified column name and value.
   *
   * @param columnName a column name
   * @param value a column value
   * @return a Boolean column instance with the specified column name and value
   */
  public static BooleanColumn of(String columnName, boolean value) { // 静态工厂方法，创建具有指定名称和值的BooleanColumn实例
    return new BooleanColumn(columnName, value); // 调用私有构造函数创建实例
  }

  /**
   * Returns a Boolean column instance with the specified column name and a null value.
   *
   * @param columnName a column name
   * @return a Boolean column instance with the specified column name and a null value
   */
  public static BooleanColumn ofNull(String columnName) { // 静态工厂方法，创建具有指定名称但值为NULL的BooleanColumn实例
    return new BooleanColumn(columnName); // 调用私有构造函数创建NULL值实例
  }
}
