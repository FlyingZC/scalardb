package com.scalar.db.io;

import static com.google.common.base.Preconditions.checkNotNull;

import com.google.common.base.MoreObjects;
import com.google.common.collect.ComparisonChain;
import java.util.Objects;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.Immutable;

/**
 * A {@code Value} (column) for a 32-bit signed integer // 表示32位有符号整数的值（列）类型
 *
 * @author Hiroyuki Yamada
 * @deprecated As of release 3.6.0. Will be removed in release 5.0.0 // 自3.6.0版本起已弃用，将在5.0.0版本中移除
 */
@Deprecated // 标记为已弃用的类
@Immutable // 标记为不可变类，线程安全
public final class IntValue implements Value<Integer> { // 实现32位整数值的不可变类，表示数据库中的整型列
  private static final String ANONYMOUS = ""; // 匿名列名的常量，用于无名值
  private final String name; // 列名，标识该值在数据库表中的名称
  private final int value; // 实际的32位整数值，存储在内存中的原始数据

  /**
   * Constructs a {@code IntValue} with the specified name and value // 使用指定的列名和整数值构造IntValue对象
   *
   * @param name name of the {@code Value} (column) // 列名参数
   * @param value value of the {@code Value} (column) // 整数值参数
   */
  public IntValue(String name, int value) { // 构造函数，初始化列名和值
    this.name = checkNotNull(name); // 使用Guava的Preconditions检查列名不为null，否则抛出NullPointerException
    this.value = value; // 直接赋值整数值
  }

  /**
   * Constructs a {@code IntValue} with the specified value. The name of this value (column) is // 使用指定的整数值构造IntValue对象，列名设为匿名
   * anonymous.
   *
   * @param value value of the {@code Value} (column) // 整数值参数
   */
  public IntValue(int value) { // 构造函数重载，仅提供值，列名自动设为空字符串
    this(ANONYMOUS, value); // 调用双参数构造函数，列名传入匿名常量
  }

  @Override // 覆盖接口方法
  @Nonnull // 注解声明返回值不为null
  public Integer get() { // 获取包装后的Integer对象值
    return value; // 返回int值自动装箱为Integer
  }

  @Override // 覆盖接口方法
  public DataType getDataType() { // 获取数据类型枚举
    return DataType.INT; // 返回32位整数类型枚举值
  }

  @Override // 覆盖接口方法
  public int getAsInt() { // 以int类型获取值
    return value; // 直接返回int值，无需转换
  }

  @Override // 覆盖接口方法
  public long getAsLong() { // 以long类型获取值
    return value; // 将int值自动提升为long返回
  }

  @Override // 覆盖接口方法
  public float getAsFloat() { // 以float类型获取值
    return value; // 将int值自动转换为float返回
  }

  @Override // 覆盖接口方法
  public double getAsDouble() { // 以double类型获取值
    return value; // 将int值自动转换为double返回
  }

  @Override // 覆盖接口方法
  @Nonnull // 注解声明返回值不为null
  public String getName() { // 获取列名
    return name; // 返回存储的列名字符串
  }

  @Override // 覆盖接口方法
  public IntValue copyWith(String name) { // 创建具有新列名的副本对象
    return new IntValue(name, value); // 使用新列名和当前值创建新的IntValue对象
  }

  @Override // 覆盖接口方法
  public void accept(ValueVisitor v) { // 接受访问者模式访问
    v.visit(this); // 调用访问者的visit方法，将自身作为参数传入
  }

  @Override // 覆盖Object类方法
  public int hashCode() { // 计算哈希码
    return Objects.hash(name, value); // 使用Objects工具类基于列名和值计算哈希码
  }

  /**
   * Indicates whether some other object is "equal to" this object. The other object is considered // 判断其他对象是否与此对象相等，相等条件包括：
   * equal if:
   *
   * <ul>
   *   <li>both super class instances are equal and // 超类实例相等且
   *   <li>it is also an {@code IntValue} and // 对方也是IntValue实例且
   *   <li>both instances have the same name and value // 两个实例的列名和值都相同
   * </ul>
   *
   * @param o an object to be tested for equality // 待测试相等性的对象参数
   * @return {@code true} if the other object is "equal to" this object otherwise {@code false} // 相等返回true，否则返回false
   */
  @Override // 覆盖Object类方法
  public boolean equals(Object o) { // 判断对象相等性
    if (o == this) { // 首先检查是否为同一对象引用
      return true; // 同一对象引用直接返回true
    }
    if (!(o instanceof IntValue)) { // 检查对象是否为IntValue类型
      return false; // 类型不匹配返回false
    }
    IntValue other = (IntValue) o; // 将对象强制转换为IntValue类型
    return (name.equals(other.name) && value == other.value); // 比较列名和值是否都相等
  }

  @Override // 覆盖Object类方法
  public String toString() { // 转换为字符串表示
    return MoreObjects.toStringHelper(this).add("name", name).add("value", value).toString(); // 使用Guava的MoreObjects工具类构建包含列名和值的字符串
  }

  @Override // 覆盖Comparable接口方法
  public int compareTo(Value<Integer> o) { // 与另一个Value对象进行比较
    return ComparisonChain.start() // 使用Guava的ComparisonChain进行链式比较
        .compare(value, o.get().intValue()) // 首先比较整数值
        .compare(name, o.getName()) // 值相等时比较列名
        .result(); // 返回比较结果
  }
}
