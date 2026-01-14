package com.scalar.db.storage.cassandra;

import static com.google.common.base.Preconditions.checkNotNull;

import com.datastax.driver.core.BoundStatement;
import com.scalar.db.common.CoreError;
import com.scalar.db.io.BigIntColumn;
import com.scalar.db.io.BlobColumn;
import com.scalar.db.io.BooleanColumn;
import com.scalar.db.io.ColumnVisitor;
import com.scalar.db.io.DateColumn;
import com.scalar.db.io.DoubleColumn;
import com.scalar.db.io.FloatColumn;
import com.scalar.db.io.IntColumn;
import com.scalar.db.io.TextColumn;
import com.scalar.db.io.TimeColumn;
import com.scalar.db.io.TimestampColumn;
import com.scalar.db.io.TimestampTZColumn;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.nio.ByteBuffer;
import java.time.LocalDate;
import java.util.Date;
import javax.annotation.concurrent.NotThreadSafe;

/**
 * A visitor class to bind {@code Value}s to a {@link BoundStatement} // 访问者类，用于将ScalarDB的Value对象绑定到Cassandra的BoundStatement中，采用访问者模式遍历不同类型的列值
 *
 * @author Hiroyuki Yamada
 */
@NotThreadSafe // 标注该类不是线程安全的，使用时需要保证线程安全
public final class ValueBinder implements ColumnVisitor { // 实现ColumnVisitor接口，用于访问不同类型的列并将其值绑定到Cassandra的BoundStatement中
  private final BoundStatement bound; // Cassandra的BoundStatement对象，用于存储预编译语句的绑定参数，final确保引用不变
  private int i; // 当前绑定的参数索引位置，用于按顺序绑定参数到BoundStatement中

  /**
   * Constructs {@code ValueBinder} with the specified {@code BoundStatement} // 构造函数，使用指定的BoundStatement创建ValueBinder实例
   *
   * @param bound a {@code BoundStatement} to be bound // 需要绑定参数的Cassandra BoundStatement对象
   */
  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告：允许暴露可变的外部引用（BoundStatement），这是有意为之的设计
  public ValueBinder(BoundStatement bound) { // 构造函数，初始化ValueBinder实例
    this.bound = checkNotNull(bound); // 使用Preconditions.checkNotNull确保bound参数不为null，否则抛出NullPointerException
    i = 0; // 初始化参数索引为0，从第一个参数开始绑定
  }

  @Override
  public void visit(BooleanColumn column) { // 访问BooleanColumn类型列的方法，将布尔值绑定到BoundStatement中
    if (column.hasNullValue()) { // 检查列值是否为null
      bound.setToNull(i++); // 如果为null，将当前索引位置设置为null，然后索引递增
    } else { // 如果列值不为null
      bound.setBool(i++, column.getBooleanValue()); // 将布尔值绑定到当前索引位置，然后索引递增
    }
  }

  @Override
  public void visit(IntColumn column) { // 访问IntColumn类型列的方法，将整数值绑定到BoundStatement中
    if (column.hasNullValue()) { // 检查列值是否为null
      bound.setToNull(i++); // 如果为null，将当前索引位置设置为null，然后索引递增
    } else { // 如果列值不为null
      bound.setInt(i++, column.getIntValue()); // 将整数值绑定到当前索引位置，然后索引递增
    }
  }

  @Override
  public void visit(BigIntColumn column) { // 访问BigIntColumn类型列的方法，将长整数值绑定到BoundStatement中
    if (column.hasNullValue()) { // 检查列值是否为null
      bound.setToNull(i++); // 如果为null，将当前索引位置设置为null，然后索引递增
    } else { // 如果列值不为null
      bound.setLong(i++, column.getBigIntValue()); // 将长整数值绑定到当前索引位置，然后索引递增
    }
  }

  @Override
  public void visit(FloatColumn column) { // 访问FloatColumn类型列的方法，将浮点数值绑定到BoundStatement中
    if (column.hasNullValue()) { // 检查列值是否为null
      bound.setToNull(i++); // 如果为null，将当前索引位置设置为null，然后索引递增
    } else { // 如果列值不为null
      bound.setFloat(i++, column.getFloatValue()); // 将浮点数值绑定到当前索引位置，然后索引递增
    }
  }

  @Override
  public void visit(DoubleColumn column) { // 访问DoubleColumn类型列的方法，将双精度浮点数值绑定到BoundStatement中
    if (column.hasNullValue()) { // 检查列值是否为null
      bound.setToNull(i++); // 如果为null，将当前索引位置设置为null，然后索引递增
    } else { // 如果列值不为null
      bound.setDouble(i++, column.getDoubleValue()); // 将双精度浮点数值绑定到当前索引位置，然后索引递增
    }
  }

  @Override
  public void visit(TextColumn column) { // 访问TextColumn类型列的方法，将文本字符串值绑定到BoundStatement中
    if (column.hasNullValue()) { // 检查列值是否为null
      bound.setToNull(i++); // 如果为null，将当前索引位置设置为null，然后索引递增
    } else { // 如果列值不为null
      assert column.getTextValue() != null; // 断言文本值不为null，用于开发阶段检测逻辑错误
      bound.setString(i++, column.getTextValue()); // 将文本字符串值绑定到当前索引位置，然后索引递增
    }
  }

  @Override
  public void visit(BlobColumn column) { // 访问BlobColumn类型列的方法，将二进制大对象值绑定到BoundStatement中
    if (column.hasNullValue()) { // 检查列值是否为null
      bound.setToNull(i++); // 如果为null，将当前索引位置设置为null，然后索引递增
    } else { // 如果列值不为null
      assert column.getBlobValueAsBytes() != null; // 断言二进制数据不为null，用于开发阶段检测逻辑错误
      byte[] b = column.getBlobValueAsBytes(); // 获取二进制数据的字节数组表示
      bound.setBytes(i++, (ByteBuffer) ByteBuffer.allocate(b.length).put(b).flip()); // 将字节数组转换为ByteBuffer并绑定到当前索引位置，flip()用于切换读写模式，然后索引递增
    }
  }

  @Override
  public void visit(DateColumn column) { // 访问DateColumn类型列的方法，将日期值绑定到BoundStatement中
    if (column.hasNullValue()) { // 检查列值是否为null
      bound.setToNull(i++); // 如果为null，将当前索引位置设置为null，然后索引递增
    } else { // 如果列值不为null
      assert column.getDateValue() != null; // 断言日期值不为null，用于开发阶段检测逻辑错误
      LocalDate date = column.getDateValue(); // 获取LocalDate类型的日期值
      bound.setDate( // 将日期值绑定到BoundStatement中
          i++, // 当前索引位置，绑定后递增
          com.datastax.driver.core.LocalDate.fromYearMonthDay( // 将Java的LocalDate转换为Cassandra的LocalDate
              date.getYear(), date.getMonthValue(), date.getDayOfMonth())); // 提取年、月、日信息并创建Cassandra的LocalDate对象
    }
  }

  @Override
  public void visit(TimeColumn column) { // 访问TimeColumn类型列的方法，将时间值绑定到BoundStatement中
    if (column.hasNullValue()) { // 检查列值是否为null
      bound.setToNull(i++); // 如果为null，将当前索引位置设置为null，然后索引递增
    } else { // 如果列值不为null
      assert column.getTimeValue() != null; // 断言时间值不为null，用于开发阶段检测逻辑错误
      bound.setTime(i++, column.getTimeValue().toNanoOfDay()); // 将LocalTime转换为纳秒数（一天中的纳秒数）并绑定到当前索引位置，然后索引递增
    }
  }

  @Override
  public void visit(TimestampColumn column) { // 访问TimestampColumn类型列的方法，处理时间戳类型
    throw new UnsupportedOperationException( // 抛出不支持操作异常，因为Cassandra不支持Timestamp类型
        CoreError.CASSANDRA_TIMESTAMP_TYPE_NOT_SUPPORTED.buildMessage(column.getName())); // 使用CoreError构建错误消息，包含列名信息
  }

  @Override
  public void visit(TimestampTZColumn column) { // 访问TimestampTZColumn类型列的方法，将带时区的时间戳值绑定到BoundStatement中
    if (column.hasNullValue()) { // 检查列值是否为null
      bound.setToNull(i++); // 如果为null，将当前索引位置设置为null，然后索引递增
    } else { // 如果列值不为null
      assert column.getTimestampTZValue() != null; // 断言带时区的时间戳值不为null，用于开发阶段检测逻辑错误
      bound.setTimestamp(i++, Date.from(column.getTimestampTZValue())); // 将Instant转换为java.util.Date并绑定到当前索引位置，然后索引递增
    }
  }
}