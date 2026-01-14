package com.scalar.db.io;

import static com.google.common.base.Preconditions.checkNotNull;

import com.google.common.base.MoreObjects;
import com.google.common.collect.ComparisonChain;
import java.util.Objects;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.Immutable;

/**
 * A {@code Value} (column) for a double precision floating point number // 表示双精度浮点数的值（列）对象
 *
 * @author Hiroyuki Yamada
 * @deprecated As of release 3.6.0. Will be removed in release 5.0.0 // 自3.6.0版本起已弃用，将在5.0.0版本中移除
 */
@Deprecated
@Immutable
public final class DoubleValue implements Value<Double> { // DoubleValue类：表示双精度浮点数的不可变值对象，实现了Value接口，用于在ScalarDB框架中表示double类型的数据列
  private static final String ANONYMOUS = ""; // 匿名列名的常量，用于表示没有名字的值
  private final String name; // 列名，标识该值所属的列
  private final double value; // 实际存储的双精度浮点数值

  /**
   * Constructs a {@code DoubleValue} with the specified name and value // 使用指定的名称和值构造DoubleValue对象
   *
   * @param name name of the {@code Value} (column) // 列名
   * @param value value of the {@code Value} (column) // 列值
   */
  public DoubleValue(String name, double value) { // 构造函数：创建一个具有指定名称和值的双精度浮点数对象
    this.name = checkNotNull(name); // 使用Preconditions.checkNotNull检查name不为null，确保列名有效
    this.value = value; // 将传入的value赋值给成员变量
  }

  /**
   * Constructs a {@code DoubleValue} with the specified value. The name of this value (column) is // 使用指定的值构造DoubleValue对象，该值（列）的名称是匿名的
   * anonymous.
   *
   * @param value value of the {@code Value} (column) // 列值
   */
  public DoubleValue(double value) { // 构造函数：创建一个匿名（无名称）的双精度浮点数对象，内部调用带名称的构造函数并传入ANONYMOUS常量
    this(ANONYMOUS, value); // 调用双参数构造函数，name使用空字符串表示匿名
  }

  @Override
  @Nonnull
  public Double get() { // 获取存储的双精度浮点数值，返回包装后的Double对象
    return value; // 返回成员变量value的值
  }

  @Override
  public DataType getDataType() { // 获取该值的数据类型
    return DataType.DOUBLE; // 返回DataType.DOUBLE枚举值，表示这是双精度浮点类型
  }

  @Override
  public double getAsDouble() { // 以基本类型double返回值
    return value; // 直接返回成员变量value
  }

  @Override
  @Nonnull
  public String getName() { // 获取列名
    return name; // 返回成员变量name
  }

  @Override
  public DoubleValue copyWith(String name) { // 创建一个新的DoubleValue对象，使用新的名称但保持相同的值
    return new DoubleValue(name, value); // 返回一个新的DoubleValue实例，name为参数传入的新名称，value保持原值
  }

  @Override
  public void accept(ValueVisitor v) { // 接受访问者模式中的访问者，让访问者访问当前对象
    v.visit(this); // 调用访问者的visit方法，将当前DoubleValue对象作为参数传入，实现访问者模式
  }

  @Override
  public int hashCode() { // 计算对象的哈希码，用于基于哈希的集合（如HashMap、HashSet）
    return Objects.hash(name, value); // 使用Objects.hash方法基于name和value计算哈希码，确保相等的对象有相同的哈希码
  }

  /**
   * Indicates whether some other object is "equal to" this object. The other object is considered // 判断其他对象是否与当前对象"相等"。其他对象被认为相等，如果：
   * equal if:
   *
   * <ul>
   *   <li>both super class instances are equal and // 父类实例相等，且
   *   <li>it is also an {@code DoubleValue} and // 它也是DoubleValue实例，且
   *   <li>both instances have the same name and value // 两个实例具有相同的名称和值
   * </ul>
   *
   * @param o an object to be tested for equality // 要测试相等性的对象
   * @return {@code true} if the other object is "equal to" this object otherwise {@code false} // 如果其他对象与当前对象相等则返回true，否则返回false
   */
  @Override
  public boolean equals(Object o) { // 重写equals方法，用于比较两个DoubleValue对象是否相等
    if (o == this) { // 检查是否是同一个对象引用
      return true; // 如果是同一个对象，直接返回true
    }
    if (!(o instanceof DoubleValue)) { // 检查o是否是DoubleValue的实例
      return false; // 如果不是DoubleValue实例，返回false
    }
    DoubleValue other = (DoubleValue) o; // 将o强制转换为DoubleValue类型
    return (name.equals(other.name) && value == other.value); // 比较name是否相等且value是否相等（使用==比较double值）
  }

  @Override
  public String toString() { // 重写toString方法，返回对象的字符串表示
    return MoreObjects.toStringHelper(this).add("name", name).add("value", value).toString(); // 使用Google Guava的MoreObjects工具类构建包含name和value的字符串表示
  }

  @Override
  public int compareTo(Value<Double> o) { // 实现Comparable接口的compareTo方法，用于比较两个Value对象
    return ComparisonChain.start() // 使用Google Guava的ComparisonChain进行链式比较，避免多次比较
        .compare(value, o.get().doubleValue()) // 首先比较value值，将o的值转换为double类型进行比较
        .compare(name, o.getName()) // 如果value相等，则比较name字符串
        .result(); // 返回最终的比较结果（-1、0或1）
  }
}
