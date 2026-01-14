package com.scalar.db.storage.cosmos; // Cosmos存储后端的包声明，包含CosmosDB相关的实现类

import com.scalar.db.io.BigIntColumn; // 导入BigIntColumn类型，用于处理大整数列
import com.scalar.db.io.BlobColumn; // 导入BlobColumn类型，用于处理二进制大对象列
import com.scalar.db.io.BooleanColumn; // 导入BooleanColumn类型，用于处理布尔值列
import com.scalar.db.io.ColumnVisitor; // 导入ColumnVisitor接口，用于访问者模式遍历不同类型的列
import com.scalar.db.io.DateColumn; // 导入DateColumn类型，用于处理日期列
import com.scalar.db.io.DoubleColumn; // 导入DoubleColumn类型，用于处理双精度浮点数列
import com.scalar.db.io.FloatColumn; // 导入FloatColumn类型，用于处理单精度浮点数列
import com.scalar.db.io.IntColumn; // 导入IntColumn类型，用于处理整数列
import com.scalar.db.io.TextColumn; // 导入TextColumn类型，用于处理文本列
import com.scalar.db.io.TimeColumn; // 导入TimeColumn类型，用于处理时间列
import com.scalar.db.io.TimestampColumn; // 导入TimestampColumn类型，用于处理时间戳列
import com.scalar.db.io.TimestampTZColumn; // 导入TimestampTZColumn类型，用于处理带时区的时间戳列
import com.scalar.db.util.TimeRelatedColumnEncodingUtils; // 导入时间相关列编码工具类，用于日期、时间、时间戳的编码转换
import java.util.Base64; // 导入Base64工具类，用于Blob类型数据的Base64编码
import java.util.function.Consumer; // 导入Consumer函数式接口，用于接收并处理绑定的值
import javax.annotation.concurrent.NotThreadSafe; // 导入注解，标记该类不是线程安全的

/**
 * A visitor class to bind {@code Value}s to a {@link StringBuilder}. // 一个访问者类，用于将值绑定到StringBuilder中，通过访问者模式处理不同类型的列值转换

 *
 * @author Yuji Ito // 作者信息
 */
@NotThreadSafe // 标记该类不是线程安全的，多线程环境下需要外部同步
public final class ValueBinder implements ColumnVisitor { // ValueBinder类实现ColumnVisitor接口，作为访问者将不同类型的列值转换为适合CosmosDB格式的值
  private Consumer<Object> consumer; // 成员变量：消费者函数对象，用于接收转换后的值并执行后续处理逻辑

  public ValueBinder() {} // 默认构造函数，创建ValueBinder实例，此时consumer尚未设置

  public void set(Consumer<Object> consumer) { // 设置消费者函数的方法，用于指定如何处理绑定后的值
    this.consumer = consumer; // 将传入的consumer赋值给成员变量，后续的visit方法将使用此consumer处理值
  }

  @Override
  public void visit(BooleanColumn column) { // 访问BooleanColumn的方法，处理布尔类型列的值绑定
    consumer.accept(column.getValueAsObject()); // 将布尔列的值转换为Object类型并通过consumer接收处理
  }

  @Override
  public void visit(IntColumn column) { // 访问IntColumn的方法，处理整数类型列的值绑定
    consumer.accept(column.getValueAsObject()); // 将整数列的值转换为Object类型并通过consumer接收处理
  }

  @Override
  public void visit(BigIntColumn column) { // 访问BigIntColumn的方法，处理大整数类型列的值绑定
    consumer.accept(column.getValueAsObject()); // 将大整数列的值转换为Object类型并通过consumer接收处理
  }

  @Override
  public void visit(FloatColumn column) { // 访问FloatColumn的方法，处理单精度浮点数类型列的值绑定
    consumer.accept(column.getValueAsObject()); // 将单精度浮点数列的值转换为Object类型并通过consumer接收处理
  }

  @Override
  public void visit(DoubleColumn column) { // 访问DoubleColumn的方法，处理双精度浮点数类型列的值绑定
    consumer.accept(column.getValueAsObject()); // 将双精度浮点数列的值转换为Object类型并通过consumer接收处理
  }

  @Override
  public void visit(TextColumn column) { // 访问TextColumn的方法，处理文本类型列的值绑定
    consumer.accept(column.getValueAsObject()); // 将文本列的值转换为Object类型并通过consumer接收处理
  }

  @Override
  public void visit(BlobColumn column) { // 访问BlobColumn的方法，处理二进制大对象类型列的值绑定
    if (column.hasNullValue()) { // 检查Blob列的值是否为null
      consumer.accept(null); // 如果值为null，则直接将null传递给consumer
    } else { // 如果值不为null
      consumer.accept(Base64.getEncoder().encodeToString(column.getBlobValueAsBytes())); // 将Blob字节数组进行Base64编码转换为字符串后传递给consumer
    }
  }

  @Override
  public void visit(DateColumn column) { // 访问DateColumn的方法，处理日期类型列的值绑定
    if (column.hasNullValue()) { // 检查日期列的值是否为null
      consumer.accept(null); // 如果值为null，则直接将null传递给consumer
    } else { // 如果值不为null
      consumer.accept(TimeRelatedColumnEncodingUtils.encode(column)); // 使用时间相关列编码工具对日期列进行编码转换后传递给consumer
    }
  }

  @Override
  public void visit(TimeColumn column) { // 访问TimeColumn的方法，处理时间类型列的值绑定
    if (column.hasNullValue()) { // 检查时间列的值是否为null
      consumer.accept(null); // 如果值为null，则直接将null传递给consumer
    } else { // 如果值不为null
      consumer.accept(TimeRelatedColumnEncodingUtils.encode(column)); // 使用时间相关列编码工具对时间列进行编码转换后传递给consumer
    }
  }

  @Override
  public void visit(TimestampColumn column) { // 访问TimestampColumn的方法，处理时间戳类型列的值绑定
    if (column.hasNullValue()) { // 检查时间戳列的值是否为null
      consumer.accept(null); // 如果值为null，则直接将null传递给consumer
    } else { // 如果值不为null
      consumer.accept(TimeRelatedColumnEncodingUtils.encode(column)); // 使用时间相关列编码工具对时间戳列进行编码转换后传递给consumer
    }
  }

  @Override
  public void visit(TimestampTZColumn column) { // 访问TimestampTZColumn的方法，处理带时区的时间戳类型列的值绑定
    if (column.hasNullValue()) { // 检查带时区的时间戳列的值是否为null
      consumer.accept(null); // 如果值为null，则直接将null传递给consumer
    } else { // 如果值不为null
      consumer.accept(TimeRelatedColumnEncodingUtils.encode(column)); // 使用时间相关列编码工具对带时区的时间戳列进行编码转换后传递给consumer
    }
  }
}