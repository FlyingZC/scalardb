package com.scalar.db.io;

import static com.google.common.base.Preconditions.checkNotNull;

import com.google.common.base.MoreObjects;
import com.google.common.collect.ComparisonChain;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Optional;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.concurrent.Immutable;

/**
 * A {@code Value} (column) for a string // 表示字符串类型的值（列），是ScalarDB框架中用于存储文本数据的不可变值对象
 *
 * @author Hiroyuki Yamada
 * @deprecated As of release 3.6.0. Will be removed in release 5.0.0 // 已废弃，将在5.0.0版本移除
 */
@Deprecated
@Immutable
public final class TextValue implements Value<Optional<String>> { // 文本值类，实现了Value接口，用于表示可选的字符串类型列值，采用不可变设计模式确保线程安全
  private static final String ANONYMOUS = ""; // 匿名列名的常量，用于表示没有指定列名的值
  private final String name; // 列名，标识该值在数据库表中的列名称，不可变字段
  private final Optional<String> value; // 实际的文本值，使用Optional包装以支持null值，不可变字段

  /**
   * Constructs a {@code TextValue} with the specified name and value // 构造一个具有指定列名和字节数组值的TextValue对象
   *
   * @param name name of the {@code Value} (column) // 列名参数
   * @param value value of the {@code Value} (column) in byte array // 字节数组形式的值参数
   * @deprecated As of release 3.5.0. Will be removed in release 5.0.0 // 已废弃，建议使用String参数的构造方法
   */
  @Deprecated
  public TextValue(String name, @Nullable byte[] value) { // 使用字节数组构造TextValue，内部会转换为UTF-8编码的字符串
    this.name = checkNotNull(name); // 校验列名不为空，使用Guava的Preconditions工具
    if (value == null) { // 如果字节数组为null
      this.value = Optional.empty(); // 将值设置为空的Optional，表示该列为null
    } else { // 如果字节数组不为null
      this.value = Optional.of(new String(value, StandardCharsets.UTF_8)); // 使用UTF-8编码将字节数组转换为字符串，并用Optional包装
    }
  }

  /**
   * Constructs a {@code TextValue} with the specified value. The name of this value (column) is // 构造一个匿名列名的TextValue对象
   * anonymous. // 列名将被设置为空字符串
   *
   * @param value value of the {@code Value} (column) // 字节数组形式的值参数
   * @deprecated As of release 3.5.0. Will be removed in release 5.0.0 // 已废弃，建议使用String参数的构造方法
   */
  @Deprecated
  public TextValue(@Nullable byte[] value) { // 使用字节数组构造匿名TextValue，列名默认为空字符串
    this(ANONYMOUS, value); // 调用双参数构造函数，将列名设置为ANONYMOUS常量（空字符串）
  }

  /**
   * Constructs a {@code TextValue} with the specified name and value // 构造一个具有指定列名和字符串值的TextValue对象
   *
   * @param name name of the {@code Value} (column) // 列名参数
   * @param value value of the {@code Value} (column) in {@code String} // 字符串形式的值参数
   */
  public TextValue(String name, @Nullable String value) { // 使用字符串构造TextValue，这是推荐的构造方法
    checkNotNull(name); // 校验列名不为空
    this.name = name; // 设置列名
    if (value == null) { // 如果字符串值为null
      this.value = Optional.empty(); // 将值设置为空的Optional，表示该列为null
    } else { // 如果字符串值不为null
      this.value = Optional.of(value); // 用Optional包装字符串值
    }
  }

  /**
   * Constructs a {@code TextValue} with the specified value. The name of this value (column) is // 构造一个匿名列名的TextValue对象
   * anonymous. // 列名将被设置为空字符串
   *
   * @param value value of the {@code Value} (column) // 字符串形式的值参数
   */
  public TextValue(@Nullable String value) { // 使用字符串构造匿名TextValue，列名默认为空字符串
    this(ANONYMOUS, value); // 调用双参数构造函数，将列名设置为ANONYMOUS常量（空字符串）
  }

  @Override
  @Nonnull
  public Optional<String> get() { // 获取该TextValue的字符串值，返回Optional包装的字符串
    return value; // 直接返回内部的Optional<String>值
  }

  @Override
  public DataType getDataType() { // 获取该值的数据类型
    return DataType.TEXT; // 返回DataType.TEXT枚举值，表示这是文本类型
  }

  /**
   * Returns the value of this {@code Value} (column) // 获取该列的值，以字节数组形式返回
   *
   * @return an {@code Optional} of the content of this {@code Value} in byte array // 返回Optional包装的字节数组
   * @deprecated As of release 3.2.0, replaced by {@link #getAsBytes()}. Will be removed in release // 已废弃，建议使用getAsBytes()方法
   *     5.0.0
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  @Nonnull
  public Optional<byte[]> getBytes() { // 获取字节数组形式的值（已废弃）
    return getAsBytes(); // 委托给getAsBytes()方法实现
  }

  /**
   * Returns the value of this {@code Value} (column) // 获取该列的值，以字符串形式返回
   *
   * @return an {@code Optional} of the content of this {@code Value} in {@code String} // 返回Optional包装的字符串
   * @deprecated As of release 3.2.0, replaced by {@link #getAsString()}. Will be removed in release // 已废弃，建议使用getAsString()方法
   *     5.0.0
   */
  @SuppressWarnings("InlineMeSuggester")
  @Deprecated
  @Nonnull
  public Optional<String> getString() { // 获取字符串形式的值（已废弃）
    return get(); // 委托给get()方法实现
  }

  @Override
  public Optional<String> getAsString() { // 将值作为字符串返回，实现Value接口的方法
    return get(); // 委托给get()方法，直接返回Optional<String>
  }

  @Override
  public Optional<byte[]> getAsBytes() { // 将值作为字节数组返回，实现Value接口的方法
    return value.map(v -> v.getBytes(StandardCharsets.UTF_8)); // 使用map函数将字符串转换为UTF-8编码的字节数组
  }

  @Override
  public Optional<ByteBuffer> getAsByteBuffer() { // 将值作为ByteBuffer返回，实现Value接口的方法
    return getAsBytes().map(ByteBuffer::wrap); // 先获取字节数组，然后用map包装成ByteBuffer对象
  }

  @Override
  @Nonnull
  public String getName() { // 获取该值的列名
    return name; // 直接返回列名字段
  }

  @Override
  public TextValue copyWith(String name) { // 创建一个新的TextValue对象，使用指定的列名但保留当前值
    return value // 返回基于当前值创建的新TextValue
        .map(s -> new TextValue(name, s)) // 如果值存在，创建新TextValue使用新列名和原值
        .orElseGet(() -> new TextValue(name, (String) null)); // 如果值为空，创建新TextValue使用新列名和null值
  }

  @Override
  public void accept(ValueVisitor v) { // 接受访问者模式的访问，实现Value接口的方法
    v.visit(this); // 调用访问者的visit方法，让访问者处理这个TextValue对象
  }

  @Override
  public int hashCode() { // 计算该对象的哈希码
    return Objects.hash(name, value); // 使用Objects工具类基于列名和值计算哈希码
  }

  /**
   * Indicates whether some other object is "equal to" this object. The other object is considered // 判断其他对象是否与当前对象相等
   * equal if: // 相等条件如下
   *
   * <ul>
   *   <li>both super class instances are equal and // 父类实例相等
   *   <li>it is also an {@code TextValue} and // 对象也是TextValue类型
   *   <li>both instances have the same name and value // 两个实例的列名和值都相同
   * </ul>
   *
   * @param o an object to be tested for equality // 待比较的对象
   * @return {@code true} if the other object is "equal to" this object otherwise {@code false} // 如果相等返回true，否则返回false
   */
  @Override
  public boolean equals(Object o) { // 重写equals方法，实现对象相等性比较
    if (o == this) { // 如果是同一个对象引用
      return true; // 直接返回true
    }
    if (!(o instanceof TextValue)) { // 如果对象不是TextValue类型
      return false; // 返回false
    }
    TextValue other = (TextValue) o; // 将对象转换为TextValue类型
    return name.equals(other.name) && value.equals(other.value); // 比较列名和值是否都相等
  }

  @Override
  public String toString() { // 将对象转换为字符串表示
    return MoreObjects.toStringHelper(this) // 使用Guava的MoreObjects工具构建字符串
        .add("name", name) // 添加列名到字符串
        .add("value", get().toString()) // 添加值到字符串
        .toString(); // 生成最终的字符串
  }

  @Override
  public int compareTo(@Nonnull Value<Optional<String>> o) { // 实现Comparable接口，用于TextValue对象的比较
    if (value.isPresent() && o.get().isPresent()) { // 如果当前值和比较对象的值都存在
      return ComparisonChain.start() // 使用Guava的ComparisonChain进行链式比较
          .compare(value.get(), o.get().get()) // 先比较值的大小
          .compare(name, o.getName()) // 如果值相等，再比较列名
          .result(); // 返回比较结果
    } else { // 如果至少有一个值为空
      // either bytes or o.bytes is empty // 处理空值情况
      if (value.isPresent()) { // 如果当前值存在而比较对象值为空
        return 1; // 当前对象大于比较对象
      } else if (o.get().isPresent()) { // 如果当前值为空而比较对象值存在
        return -1; // 当前对象小于比较对象
      } else { // 如果两个值都为空
        return 0; // 两个对象相等
      }
    }
  }
}
