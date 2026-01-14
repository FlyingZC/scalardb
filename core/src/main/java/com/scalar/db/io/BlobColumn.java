package com.scalar.db.io;

import com.google.common.base.MoreObjects;
import com.google.common.collect.ComparisonChain;
import com.google.common.primitives.UnsignedBytes;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Objects;
import java.util.Optional;
import javax.annotation.Nullable;
import javax.annotation.concurrent.Immutable;

/** A {@code Column} for an BLOB type. */ // 表示这是一个用于BLOB（二进制大对象）类型的列实现类
@Immutable // 标记该类为不可变类，线程安全，实例创建后状态不可改变
public class BlobColumn implements Column<ByteBuffer> { // BlobColumn类，实现Column接口，泛型类型为ByteBuffer，用于存储二进制数据列

  private final String name; // 列名，使用final修饰确保不可变
  @Nullable private final byte[] value; // 二进制数据值，使用byte数组存储，@Nullable表示可以为null，final修饰确保不可变

  private BlobColumn(String name, @Nullable ByteBuffer value) { // 私有构造函数，接收列名和ByteBuffer类型的值
    this.name = Objects.requireNonNull(name); // 设置列名，Objects.requireNonNull确保name不为null
    if (value == null) { // 如果传入的值为null
      this.value = null; // 则将内部value设置为null
    } else { // 如果传入的值不为null
      this.value = new byte[value.remaining()]; // 创建一个新的byte数组，长度为ByteBuffer中剩余的字节数
      value.get(this.value); // 从ByteBuffer中读取所有剩余字节到新创建的value数组中
    }
  }

  private BlobColumn(String name, @Nullable byte[] value) { // 私有构造函数，接收列名和byte数组类型的值
    this.name = name; // 设置列名
    if (value == null) { // 如果传入的值为null
      this.value = null; // 则将内部value设置为null
    } else { // 如果传入的值不为null
      this.value = new byte[value.length]; // 创建一个新的byte数组，长度与传入的value数组相同
      System.arraycopy(value, 0, this.value, 0, value.length); // 将传入的value数组内容复制到内部value数组中，实现防御性拷贝
    }
  }

  @Override // 重写Column接口的方法
  public String getName() { // 获取列名的方法
    return name; // 返回列名
  }

  @Override // 重写Column接口的方法
  public Optional<ByteBuffer> getValue() { // 获取列值的方法，返回Optional包装的ByteBuffer
    return Optional.ofNullable(getBlobValueAsByteBuffer()); // 将getBlobValueAsByteBuffer的结果包装为Optional，处理null情况
  }

  @Override // 重写Column接口的方法
  @Nullable // 标注返回值可能为null
  public ByteBuffer getBlobValueAsByteBuffer() { // 获取列值作为ByteBuffer的方法
    if (value == null) { // 如果内部value为null
      return null; // 则返回null
    }
    return ByteBuffer.wrap(value); // 将内部value数组包装为ByteBuffer返回，wrap方法不会复制数据，只是包装
  }

  @Override // 重写Column接口的方法
  @Nullable // 标注返回值可能为null
  public byte[] getBlobValueAsBytes() { // 获取列值作为byte数组的方法
    if (value == null) { // 如果内部value为null
      return null; // 则返回null
    }
    byte[] ret = new byte[value.length]; // 创建一个新的byte数组，长度与内部value相同
    System.arraycopy(value, 0, ret, 0, value.length); // 将内部value数组内容复制到新数组ret中，返回副本以保持封装性
    return ret; // 返回复制后的byte数组
  }

  @Override // 重写Column接口的方法
  public BlobColumn copyWith(String name) { // 创建一个具有新列名的BlobColumn副本的方法
    return new BlobColumn(name, value); // 使用新的列名和当前的value创建新的BlobColumn实例
  }

  @Override // 重写Column接口的方法
  public DataType getDataType() { // 获取数据类型的方法
    return DataType.BLOB; // 返回DataType.BLOB枚举值，表示这是BLOB类型
  }

  @Override // 重写Column接口的方法
  public boolean hasNullValue() { // 判断列值是否为null的方法
    return value == null; // 返回value是否为null
  }

  @Override // 重写Column接口的方法
  @Nullable // 标注返回值可能为null
  public Object getValueAsObject() { // 获取列值作为Object的方法
    return getBlobValueAsByteBuffer(); // 返回ByteBuffer形式的值
  }

  @Override // 重写Comparable接口的方法
  public int compareTo(Column<ByteBuffer> o) { // 比较两个BlobColumn的方法
    return ComparisonChain.start() // 使用Guava的ComparisonChain进行链式比较
        .compare(getName(), o.getName()) // 首先比较列名
        .compareTrueFirst(hasNullValue(), o.hasNullValue()) // 然后比较是否为null，null值排在前面
        .compare( // 最后比较实际的二进制数据
            getBlobValueAsBytes(), // 获取当前对象的字节数组
            o.getBlobValueAsBytes(), // 获取比较对象的字节数组
            Comparator.nullsFirst(UnsignedBytes.lexicographicalComparator())) // 使用无符号字节的字典序比较器，null值排在前面
        .result(); // 返回最终的比较结果
  }

  @Override // 重写Object类的equals方法
  public boolean equals(Object o) { // 判断两个对象是否相等的方法
    if (this == o) { // 如果是同一个对象引用
      return true; // 则返回true
    }
    if (!(o instanceof BlobColumn)) { // 如果o不是BlobColumn类型的实例
      return false; // 则返回false
    }
    BlobColumn that = (BlobColumn) o; // 将o强制转换为BlobColumn类型
    return Objects.equals(name, that.name) && Arrays.equals(value, that.value); // 比较列名和二进制数据是否都相等
  }

  @Override // 重写Object类的hashCode方法
  public int hashCode() { // 计算对象哈希值的方法
    int result = Objects.hash(name); // 计算列名的哈希值
    result = 31 * result + Arrays.hashCode(value); // 将列名哈希值与二进制数据哈希值组合，31是常用的乘数
    return result; // 返回最终的哈希值
  }

  @Override // 重写Column接口的方法
  public void accept(ColumnVisitor visitor) { // 接受访问者的方法，实现访问者模式
    visitor.visit(this); // 调用访问者的visit方法，将当前对象作为参数传入
  }

  @Override // 重写Object类的toString方法
  public String toString() { // 将对象转换为字符串表示的方法
    return MoreObjects.toStringHelper(this).add("name", name).add("value", value).toString(); // 使用Guava的MoreObjects构建包含name和value的字符串
  }

  /**
   * Returns a Blob column instance with the specified column name and value.
   *
   * @param columnName a column name
   * @param value a column value
   * @return a Blob column instance with the specified column name and value
   */ // 工厂方法，返回具有指定列名和ByteBuffer值的BlobColumn实例
  public static BlobColumn of(String columnName, @Nullable ByteBuffer value) { // 静态工厂方法，创建BlobColumn实例
    return new BlobColumn(columnName, value); // 调用私有构造函数创建实例
  }

  /**
   * Returns a Blob column instance with the specified column name and value.
   *
   * @param columnName a column name
   * @param value a column value
   * @return a Blob column instance with the specified column name and value
   */ // 工厂方法，返回具有指定列名和byte数组值的BlobColumn实例
  public static BlobColumn of(String columnName, @Nullable byte[] value) { // 静态工厂方法，创建BlobColumn实例
    return new BlobColumn(columnName, value); // 调用私有构造函数创建实例
  }

  /**
   * Returns a Blob column instance with the specified column name and a null value.
   *
   * @param columnName a column name
   * @return a Blob column instance with the specified column name and a null value
   */ // 工厂方法，返回具有指定列名且值为null的BlobColumn实例
  public static BlobColumn ofNull(String columnName) { // 静态工厂方法，创建值为null的BlobColumn实例
    return new BlobColumn(columnName, (ByteBuffer) null); // 调用私有构造函数，传入null作为值
  }
}
