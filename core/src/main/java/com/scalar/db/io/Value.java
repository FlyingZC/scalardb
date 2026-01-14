package com.scalar.db.io;

import java.nio.ByteBuffer;
import java.util.Optional;
import javax.annotation.Nonnull;

/**
 * An abstraction for storage entry's value (column).
 *
 * @author Hiroyuki Yamada
 * @deprecated As of release 3.6.0. Will be removed in release 5.0.0
 */ // 存储条目值（列）的抽象表示，是ScalarDB框架中所有值类型的基础接口，定义了列值的通用操作行为
@Deprecated // 标记为已弃用，从3.6.0版本开始，将在5.0.0版本中移除
public interface Value<T> extends Comparable<Value<T>> { // 泛型接口，T表示值的类型，继承Comparable以支持值的比较操作，用于实现列值的统一抽象

  /**
   * Returns the name of the value (column).
   *
   * @return the name of this value (column)
   */ // 获取该值（列）的名称，用于在数据库操作中标识特定的列
  String getName(); // 返回该值（列）的名称字符串

  /**
   * Creates a copy of the value (column) with the specified name.
   *
   * @param name name of a {@code Value}
   * @return a {@code Value} which has the same content of this value
   */ // 创建一个具有指定名称的值（列）副本，用于在需要更改列名但保持值不变的场景
  Value<T> copyWith(String name); // 接受新的列名参数，返回一个包含相同内容但名称不同的新Value对象

  /**
   * Accepts a {@link ValueVisitor} to be able to be traversed.
   *
   * @param v a visitor class used for traversing {@code Value}s (columns)
   */ // 接受访问者模式中的ValueVisitor，用于遍历和处理不同类型的值，实现类型安全的访问操作
  void accept(ValueVisitor v); // 接受一个ValueVisitor对象，让访问者处理当前Value的具体类型

  /**
   * Returns the value of this {@code Value} (column).
   *
   * @return the value of this {@code Value} (column)
   */ // 获取该值（列）的实际值，返回泛型类型T的具体值
  @Nonnull // 标注返回值不能为null，确保总是返回有效的值
  T get(); // 返回该Value对象中存储的实际值

  /**
   * Returns the data type of this {@code Value} (column).
   *
   * @return the data type of this {@code Value} (column)
   */ // 获取该值（列）的数据类型，用于类型检查和转换
  DataType getDataType(); // 返回该Value对象的数据类型枚举值

  /**
   * Returns the value of this {@code Value} (column) as a boolean type.
   *
   * @return the value of this {@code Value} (column)
   */ // 将该值（列）转换为布尔类型返回，用于需要布尔值的场景
  default boolean getAsBoolean() { // 默认方法，尝试将当前值转换为boolean类型
    throw new UnsupportedOperationException("The data type of this column is " + getDataType()); // 如果当前值类型不是布尔型，抛出不支持操作异常，提示实际的数据类型
  }

  /**
   * Returns the value of this {@code Value} (column) as an integer type.
   *
   * @return the value of this {@code Value} (column)
   */ // 将该值（列）转换为整数类型返回，用于需要整数值的场景
  default int getAsInt() { // 默认方法，尝试将当前值转换为int类型
    throw new UnsupportedOperationException("The data type of this column is " + getDataType()); // 如果当前值类型不是整型，抛出不支持操作异常，提示实际的数据类型
  }

  /**
   * Returns the value of this {@code Value} (column) as a long type.
   *
   * @return the value of this {@code Value} (column)
   */ // 将该值（列）转换为长整型返回，用于需要大整数值的场景
  default long getAsLong() { // 默认方法，尝试将当前值转换为long类型
    throw new UnsupportedOperationException("The data type of this column is " + getDataType()); // 如果当前值类型不是长整型，抛出不支持操作异常，提示实际的数据类型
  }

  /**
   * Returns the value of this {@code Value} (column) as a float type.
   *
   * @return the value of this {@code Value} (column)
   */ // 将该值（列）转换为单精度浮点型返回，用于需要浮点数的场景
  default float getAsFloat() { // 默认方法，尝试将当前值转换为float类型
    throw new UnsupportedOperationException("The data type of this column is " + getDataType()); // 如果当前值类型不是单精度浮点型，抛出不支持操作异常，提示实际的数据类型
  }

  /**
   * Returns the value of this {@code Value} (column) as a double type.
   *
   * @return the value of this {@code Value} (column)
   */ // 将该值（列）转换为双精度浮点型返回，用于需要高精度浮点数的场景
  default double getAsDouble() { // 默认方法，尝试将当前值转换为double类型
    throw new UnsupportedOperationException("The data type of this column is " + getDataType()); // 如果当前值类型不是双精度浮点型，抛出不支持操作异常，提示实际的数据类型
  }

  /**
   * Returns the value of this {@code Value} (column) as a string type.
   *
   * @return the value of this {@code Value} (column)
   */ // 将该值（列）转换为字符串类型返回，用Optional包装以处理可能为null的情况
  default Optional<String> getAsString() { // 默认方法，尝试将当前值转换为String类型，返回Optional包装
    throw new UnsupportedOperationException("The data type of this column is " + getDataType()); // 如果当前值类型不是字符串型，抛出不支持操作异常，提示实际的数据类型
  }

  /**
   * Returns the value of this {@code Value} (column) as a byte array type.
   *
   * @return the value of this {@code Value} (column)
   */ // 将该值（列）转换为字节数组类型返回，用Optional包装以处理可能为null的情况
  default Optional<byte[]> getAsBytes() { // 默认方法，尝试将当前值转换为byte[]类型，返回Optional包装
    throw new UnsupportedOperationException("The data type of this column is " + getDataType()); // 如果当前值类型不是字节数组型，抛出不支持操作异常，提示实际的数据类型
  }

  /**
   * Returns the value of this {@code Value} (column) as a byte buffer.
   *
   * @return the value of this {@code Value} (column)
   */ // 将该值（列）转换为字节缓冲区类型返回，用Optional包装以处理可能为null的情况
  default Optional<ByteBuffer> getAsByteBuffer() { // 默认方法，尝试将当前值转换为ByteBuffer类型，返回Optional包装
    throw new UnsupportedOperationException("The data type of this column is " + getDataType()); // 如果当前值类型不是字节缓冲区型，抛出不支持操作异常，提示实际的数据类型
  }
}
