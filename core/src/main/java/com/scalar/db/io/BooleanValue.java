package com.scalar.db.io;

import static com.google.common.base.Preconditions.checkNotNull;

import com.google.common.base.MoreObjects;
import com.google.common.collect.ComparisonChain;
import java.util.Objects;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.Immutable;

/**
 * A {@code Value} (column) for a boolean data // 表示布尔类型数据的值（列）对象，用于封装布尔列的名称和值
 *
 * @author Hiroyuki Yamada
 * @deprecated As of release 3.6.0. Will be removed in release 5.0.0 // 自3.6.0版本起已弃用，将在5.0.0版本中移除
 */
@Deprecated
@Immutable
public final class BooleanValue implements Value<Boolean> { // 不可变的布尔值类，实现Value接口，用于表示数据库中的布尔类型列值
  private static final String ANONYMOUS = ""; // 匿名列名的常量，用于表示没有名称的布尔值
  private final String name; // 列名，用于标识该布尔值所属的列
  private final boolean value; // 布尔值本身，存储实际的true/false数据

  /**
   * Constructs a {@code BooleanValue} with the specified name and value // 使用指定的名称和值构造BooleanValue对象
   *
   * @param name name of the {@code Value} (column) // 值（列）的名称
   * @param value value of the {@code Value} (column) // 值（列）的布尔值
   */
  public BooleanValue(String name, boolean value) { // 构造函数，创建具有指定名称和值的BooleanValue对象
    this.name = checkNotNull(name); // 使用Preconditions检查name不为null，确保列名有效
    this.value = value; // 将传入的布尔值赋给成员变量
  }

  /**
   * Constructs a {@code BooleanValue} with the specified value. The name of this value (column) is // 使用指定的值构造BooleanValue对象，该值（列）的名称是匿名的
   * anonymous.
   *
   * @param value value of the {@code Value} (column) // 值（列）的布尔值
   */
  public BooleanValue(boolean value) { // 构造函数，创建匿名名称的BooleanValue对象
    this(ANONYMOUS, value); // 调用双参数构造函数，使用空字符串作为列名
  }

  @Override
  @Nonnull
  public Boolean get() { // 获取布尔值，返回Boolean包装类型
    return value; // 返回存储的布尔值
  }

  @Override
  public DataType getDataType() { // 获取数据类型信息
    return DataType.BOOLEAN; // 返回布尔类型标识
  }

  @Override
  public boolean getAsBoolean() { // 获取原始布尔值，返回基本类型boolean
    return value; // 返回存储的布尔值
  }

  @Override
  @Nonnull
  public String getName() { // 获取列名
    return name; // 返回列名字符串
  }

  @Override
  public BooleanValue copyWith(String name) { // 创建具有新名称的副本，保持值不变
    return new BooleanValue(name, value); // 返回新构造的BooleanValue对象，使用新名称和当前值
  }

  @Override
  public void accept(ValueVisitor v) { // 接受访问者模式访问，让访问者处理此BooleanValue对象
    v.visit(this); // 调用访问者的visit方法，将当前对象传入
  }

  @Override
  public int hashCode() { // 计算哈希码，用于HashMap等数据结构
    return Objects.hash(name, value); // 使用Objects工具类基于列名和值计算哈希码
  }

  /**
   * Indicates whether some other object is "equal to" this object. The other object is considered // 判断其他对象是否与当前对象相等，满足以下条件时认为相等：父类实例相等、同为BooleanValue类型、名称和值都相同
   * equal if:
   *
   * <ul>
   *   <li>both super class instances are equal and // 父类实例相等
   *   <li>it is also an {@code BooleanValue} and // 也是BooleanValue实例
   *   <li>both instances have the same name and value // 两个实例的名称和值都相同
   * </ul>
   *
   * @param o an object to be tested for equality // 待测试相等性的对象
   * @return {@code true} if the other object is "equal to" this object otherwise {@code false} // 如果其他对象与当前对象相等则返回true，否则返回false
   */
  @Override
  public boolean equals(Object o) { // 重写equals方法，实现对象相等性比较
    if (o == this) { // 检查是否是同一个对象引用
      return true; // 如果是同一个引用，直接返回true
    }
    if (!(o instanceof BooleanValue)) { // 检查对象是否是BooleanValue类型
      return false; // 如果不是BooleanValue类型，返回false
    }
    BooleanValue other = (BooleanValue) o; // 将对象转换为BooleanValue类型
    return (name.equals(other.name) && value == other.value); // 比较列名和值是否都相等
  }

  @Override
  public String toString() { // 将对象转换为字符串表示
    return MoreObjects.toStringHelper(this).add("name", name).add("value", value).toString(); // 使用MoreObjects工具类生成包含名称和值的字符串
  }

  @Override
  public int compareTo(Value<Boolean> o) { // 实现Comparable接口，用于比较两个BooleanValue对象
    return ComparisonChain.start() // 启动比较链，支持链式比较
        .compareFalseFirst(value, o.get()) // 先比较布尔值，false排在前面
        .compare(name, o.getName()) // 如果布尔值相等，再比较列名
        .result(); // 返回比较结果
  }
}
