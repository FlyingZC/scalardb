package com.scalar.db.io;

import static com.google.common.base.Preconditions.checkNotNull;

import com.google.common.base.MoreObjects;
import com.google.common.collect.ComparisonChain;
import java.util.Objects;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.Immutable;

/**
 * A {@code Value} (column) for a single precision floating point number // 表示单精度浮点数值的 Value（列）对象，用于存储和传递 float 类型的数据
 *
 * @author Hiroyuki Yamada
 * @deprecated As of release 3.6.0. Will be removed in release 5.0.0 // 自 3.6.0 版本起已弃用，将在 5.0.0 版本中移除
 */
@Deprecated // 标记为已弃用的注解，提示开发者使用替代方案
@Immutable // 标记为不可变类，确保线程安全
public final class FloatValue implements Value<Float> { // FloatValue 类实现了 Value<Float> 接口，用于封装单精度浮点数类型的列值，属于 ScalarDB I/O 模块中值类型的实现类
  private static final String ANONYMOUS = ""; // 匿名列名的常量，用于表示没有名称的值对象
  private final String name; // 列名，标识该值对应的列名称，final 保证不可变性
  private final float value; // 实际存储的单精度浮点数值，final 保证不可变性

  /**
   * Constructs a {@code FloatValue} with the specified name and value // 使用指定的名称和值构造一个 FloatValue 对象
   *
   * @param name name of the {@code Value} (column) // Value（列）的名称
   * @param value value of the {@code Value} (column) // Value（列）的值
   */
  public FloatValue(String name, float value) { // 构造函数，创建一个带名称的 FloatValue 对象，使用 checkNotNull 确保 name 不为 null
    this.name = checkNotNull(name); // 使用 Guava 的 checkNotNull 方法验证 name 参数不为 null，否则抛出 NullPointerException
    this.value = value; // 将传入的 value 参数赋值给成员变量
  }

  /**
   * Constructs a {@code FloatValue} with the specified value. The name of this value (column) is
   * anonymous. // 使用指定的值构造一个 FloatValue 对象，该值的名称（列名）为匿名
   *
   * @param value value of the {@code Value} (column) // Value（列）的值
   */
  public FloatValue(float value) { // 构造函数，创建一个匿名（无名称）的 FloatValue 对象，用于不需要列名的场景
    this(ANONYMOUS, value); // 调用双参数构造函数，传入 ANONYMOUS 常量作为列名
  }

  @Override
  @Nonnull
  public Float get() { // 实现 Value 接口的 get 方法，返回包装的 Float 对象，@Nonnull 注解保证返回值不为 null
    return value; // 直接返回成员变量 value，float 会自动装箱为 Float 对象
  }

  @Override
  public DataType getDataType() { // 实现 Value 接口的 getDataType 方法，返回该值的数据类型
    return DataType.FLOAT; // 返回 DataType.FLOAT 枚举值，标识该值为单精度浮点类型
  }

  @Override
  public float getAsFloat() { // 实现 Value 接口的 getAsFloat 方法，直接返回原始 float 值，避免自动装箱的开销
    return value; // 直接返回成员变量 value 的原始 float 值
  }

  @Override
  public double getAsDouble() { // 实现 Value 接口的 getAsDouble 方法，将 float 值转换为 double 返回
    return value; // 返回 value，float 会自动提升为 double 类型
  }

  @Override
  @Nonnull
  public String getName() { // 实现 Value 接口的 getName 方法，返回该值的列名，@Nonnull 注解保证返回值不为 null
    return name; // 直接返回成员变量 name，即列的名称
  }

  @Override
  public FloatValue copyWith(String name) { // 实现 Value 接口的 copyWith 方法，创建一个新名称的副本对象
    return new FloatValue(name, value); // 使用新名称和当前 value 创建并返回一个新的 FloatValue 对象，保持不可变性
  }

  @Override
  public void accept(ValueVisitor v) { // 实现 Value 接口的 accept 方法，接受访问者模式的访问
    v.visit(this); // 调用访问者的 visit 方法，将 this 对象传入，实现访问者模式的双分派机制
  }

  @Override
  public int hashCode() { // 重写 Object 类的 hashCode 方法，用于支持基于哈希的集合操作
    return Objects.hash(name, value); // 使用 Objects.hash 方法基于 name 和 value 计算哈希值，确保 equals 相等的对象 hashCode 也相等
  }

  /**
   * Indicates whether some other object is "equal to" this object. The other object is considered
   * equal if: // 指示某个其他对象是否"等于"此对象，当满足以下条件时认为相等：
   *
   * <ul>
   *   <li>both super class instances are equal and // 父类实例相等且
   *   <li>it is also an {@code FloatValue} and // 对象也是 FloatValue 实例且
   *   <li>both instances have the same name and value // 两个实例具有相同的名称和值
   * </ul>
   *
   * @param o an object to be tested for equality // 要测试是否相等的对象
   * @return {@code true} if the other object is "equal to" this object otherwise {@code false} // 如果其他对象"等于"此对象则返回 true，否则返回 false
   */
  @Override
  public boolean equals(Object o) { // 重写 Object 类的 equals 方法，实现对象相等的比较逻辑
    if (o == this) { // 检查是否为同一个对象引用
      return true; // 如果是同一个引用，直接返回 true
    }
    if (!(o instanceof FloatValue)) { // 检查对象是否为 FloatValue 类型的实例
      return false; // 如果不是 FloatValue 实例，返回 false
    }
    FloatValue other = (FloatValue) o; // 将对象强制转换为 FloatValue 类型
    return (name.equals(other.name) && value == other.value); // 比较两个对象的 name 和 value 是否都相等，使用 == 比较 float 值
  }

  @Override
  public String toString() { // 重写 Object 类的 toString 方法，返回对象的字符串表示
    return MoreObjects.toStringHelper(this).add("name", name).add("value", value).toString(); // 使用 Guava 的 MoreObjects 工具类生成格式化的字符串表示，包含 name 和 value 属性
  }

  @Override
  public int compareTo(Value<Float> o) { // 实现 Comparable<Value<Float>> 接口的 compareTo 方法，用于定义 FloatValue 对象的比较规则
    return ComparisonChain.start() // 使用 Guava 的 ComparisonChain 链式比较器，确保比较逻辑清晰且高效
        .compare(value, o.get().floatValue()) // 首先比较 value 值，将另一个 Value 的值转换为 float 进行比较
        .compare(name, o.getName()) // 如果 value 相等，则比较 name 列名
        .result(); // 返回最终的比较结果，负数表示小于，0 表示相等，正数表示大于
  }
}