package com.scalar.db.io;

import static com.google.common.base.Preconditions.checkNotNull;

import com.google.common.base.MoreObjects;
import com.google.common.collect.ComparisonChain;
import com.google.common.primitives.UnsignedBytes;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.concurrent.Immutable;

/**
 * A {@code Value} (column) for a binary data // 表示二进制数据类型的值（列）对象
 *
 * @author Hiroyuki Yamada
 * @deprecated As of release 3.6.0. Will be removed in release 5.0.0 // 自3.6.0版本起已弃用，将在5.0.0版本中移除
 */
@Deprecated // 标记为已弃用的注解
@Immutable // 标记为不可变类，确保线程安全
public final class BlobValue implements Value<Optional<byte[]>> { // 不可变的二进制大对象（BLOB）值类，实现了Value接口，包装Optional<byte[]>类型
  private static final String ANONYMOUS = ""; // 匿名列名的常量，用于未指定列名的情况
  private final String name; // 列名，标识该值所属的列
  private final Optional<byte[]> value; // 二进制数据的值，使用Optional包装以支持null值

  /**
   * Constructs a {@code BlobValue} with the specified name and value // 使用指定的列名和值构造BlobValue对象
   *
   * @param name name of the {@code Value} (column) // 列名
   * @param value value of the {@code Value} (column) // 列值
   */
  public BlobValue(String name, @Nullable byte[] value) { // 构造函数，接收列名和字节数组值
    this.name = checkNotNull(name); // 校验列名非空，确保列名不为null
    if (value == null) { // 如果传入的值为null
      this.value = Optional.empty(); // 将值设置为空的Optional，表示无值
    } else { // 如果传入的值不为null
      byte[] bytes = new byte[value.length]; // 创建新的字节数组，长度与输入值相同
      System.arraycopy(value, 0, bytes, 0, value.length); // 将输入值的数据复制到新数组中，确保不可变性
      this.value = Optional.of(bytes); // 将新数组包装为Optional并赋值
    }
  }

  /**
   * Constructs a {@code BlobValue} with the specified value. The name of this value (column) is // 使用指定的值构造BlobValue对象，列名设为匿名
   * anonymous.
   *
   * @param value value of the {@code Value} (column) // 列值
   */
  public BlobValue(@Nullable byte[] value) { // 构造函数，仅接收字节数组值
    this(ANONYMOUS, value); // 调用双参数构造函数，列名使用匿名常量
  }

  /**
   * Constructs a {@code BlobValue} with the specified name and value // 使用指定的列名和ByteBuffer值构造BlobValue对象
   *
   * @param name name of the {@code Value} (column) // 列名
   * @param value value of the {@code Value} (column) // 列值，以ByteBuffer形式提供
   */
  public BlobValue(String name, @Nullable ByteBuffer value) { // 构造函数，接收列名和ByteBuffer值
    this.name = checkNotNull(name); // 校验列名非空，确保列名不为null
    if (value == null) { // 如果传入的ByteBuffer为null
      this.value = Optional.empty(); // 将值设置为空的Optional，表示无值
    } else { // 如果传入的ByteBuffer不为null
      byte[] bytes = new byte[value.remaining()]; // 创建新数组，长度为ByteBuffer剩余可读字节数
      value.get(bytes); // 从ByteBuffer中读取所有剩余字节到新数组
      this.value = Optional.of(bytes); // 将新数组包装为Optional并赋值
    }
  }

  /**
   * Constructs a {@code BlobValue} with the specified value. The name of this value (column) is // 使用指定的ByteBuffer值构造BlobValue对象，列名设为匿名
   * anonymous.
   *
   * @param value value of the {@code Value} (column) // 列值，以ByteBuffer形式提供
   */
  public BlobValue(@Nullable ByteBuffer value) { // 构造函数，仅接收ByteBuffer值
    this(ANONYMOUS, value); // 调用双参数构造函数，列名使用匿名常量
  }

  @Override // 覆盖父接口方法
  @Nonnull // 标注返回值非空
  public Optional<byte[]> get() { // 获取二进制数据值，返回Optional包装的字节数组
    return value.map( // 对Optional中的值进行映射转换
        v -> { // 如果值存在，执行lambda表达式
          byte[] bytes = new byte[v.length]; // 创建新的字节数组，长度与原值相同
          System.arraycopy(v, 0, bytes, 0, v.length); // 复制数据到新数组，确保返回副本而非原引用
          return bytes; // 返回新数组的副本
        }); // 返回映射后的Optional
  }

  @Override // 覆盖父接口方法
  public DataType getDataType() { // 获取数据类型
    return DataType.BLOB; // 返回BLOB数据类型枚举值
  }

  @Override // 覆盖父接口方法
  public Optional<byte[]> getAsBytes() { // 以字节数组形式获取值
    return get(); // 直接调用get()方法返回
  }

  @Override // 覆盖父接口方法
  public Optional<ByteBuffer> getAsByteBuffer() { // 以ByteBuffer形式获取值
    return get().map(ByteBuffer::wrap); // 将字节数组包装为ByteBuffer并返回
  }

  @Override // 覆盖父接口方法
  @Nonnull // 标注返回值非空
  public String getName() { // 获取列名
    return name; // 返回列名字段
  }

  @Override // 覆盖父接口方法
  public BlobValue copyWith(String name) { // 创建具有新列名的副本
    if (value.isPresent()) { // 如果值存在
      byte[] bytes = new byte[value.get().length]; // 创建新数组
      System.arraycopy(value.get(), 0, bytes, 0, value.get().length); // 复制值到新数组
      return new BlobValue(name, bytes); // 返回新列名的BlobValue对象
    } else { // 如果值不存在
      return new BlobValue(name, (byte[]) null); // 返回新列名且值为null的BlobValue对象
    }
  }

  @Override // 覆盖父接口方法
  public void accept(ValueVisitor v) { // 接受访问者模式的访问
    v.visit(this); // 调用访问者的visit方法，传入当前对象
  }

  @Override // 覆盖Object类方法
  public int hashCode() { // 计算哈希码
    return Objects.hash(name, Arrays.hashCode(value.orElse(null))); // 基于列名和字节数组的哈希码计算综合哈希值
  }

  /**
   * Indicates whether some other object is "equal to" this object. The other object is considered // 判断其他对象是否与此对象相等
   * equal if:
   *
   * <ul>
   *   <li>both super class instances are equal and // 父类实例相等且
   *   <li>it is also an {@code BlogValue} and // 对方也是BlobValue且
   *   <li>both instances have the same name and value // 两个实例具有相同的列名和值
   * </ul>
   *
   * @param o an object to be tested for equality // 待测试相等性的对象
   * @return {@code true} if the other object is "equal to" this object otherwise {@code false} // 如果相等返回true，否则返回false
   */
  @Override // 覆盖Object类方法
  public boolean equals(Object o) { // 判断对象相等性
    if (o == this) { // 如果是同一个对象引用
      return true; // 直接返回true
    }
    if (!(o instanceof BlobValue)) { // 如果对方不是BlobValue类型
      return false; // 返回false
    }
    BlobValue other = (BlobValue) o; // 将对象转换为BlobValue类型
    if (!name.equals(other.name)) { // 如果列名不相等
      return false; // 返回false
    }
    if (value.isPresent() && other.value.isPresent()) { // 如果双方的值都存在
      return Arrays.equals(value.get(), other.value.get()); // 比较字节数组内容是否相等
    }
    return !value.isPresent() && !other.value.isPresent(); // 检查双方的值是否都不存在（都为null）
  }

  @Override // 覆盖Object类方法
  public String toString() { // 转换为字符串表示
    return MoreObjects.toStringHelper(this) // 使用MoreObjects工具类构建toString
        .add("name", name) // 添加列名
        .add("value", value.map(Arrays::toString).toString()) // 添加值的字符串表示
        .toString(); // 生成最终字符串
  }

  @Override // 覆盖Comparable接口方法
  public int compareTo(@Nonnull Value<Optional<byte[]>> o) { // 与另一个Value对象比较
    if (value.isPresent() && o.get().isPresent()) { // 如果双方的值都存在
      return ComparisonChain.start() // 使用比较链进行多级比较
          .compare(value.get(), o.get().get(), UnsignedBytes.lexicographicalComparator()) // 首先按字节数组的字典序比较
          .compare(name, o.getName()) // 然后按列名比较
          .result(); // 返回比较结果
    } else { // 如果至少有一方的值不存在
      // either bytes or o.bytes is empty // 字节数组或对方的字节数组为空
      if (value.isPresent()) { // 如果当前对象的值存在而对方不存在
        return 1; // 当前对象大于对方
      } else if (o.get().isPresent()) { // 如果对方的值存在而当前对象不存在
        return -1; // 当前对象小于对方
      } else { // 如果双方的值都不存在
        return 0; // 两者相等
      }
    }
  }
}
