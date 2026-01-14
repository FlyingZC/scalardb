package com.scalar.db.storage.dynamo.bytes;

import com.scalar.db.api.Scan.Ordering.Order;
import com.scalar.db.io.BigIntColumn;
import com.scalar.db.io.BlobColumn;
import com.scalar.db.io.BooleanColumn;
import com.scalar.db.io.Column;
import com.scalar.db.io.ColumnVisitor;
import com.scalar.db.io.DateColumn;
import com.scalar.db.io.DoubleColumn;
import com.scalar.db.io.FloatColumn;
import com.scalar.db.io.IntColumn;
import com.scalar.db.io.Key;
import com.scalar.db.io.TextColumn;
import com.scalar.db.io.TimeColumn;
import com.scalar.db.io.TimestampColumn;
import com.scalar.db.io.TimestampTZColumn;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.Map;
import javax.annotation.concurrent.NotThreadSafe;

/** An encoder that converts a key to bytes while preserving the sort order. */ // 将键转换为字节数组的编码器，同时保持排序顺序，确保编码后的字节可以按字典序正确排序
@NotThreadSafe
public class KeyBytesEncoder implements ColumnVisitor { // 实现ColumnVisitor接口以支持访问者模式，能够处理不同类型的列数据

  private ByteBuffer dst; // 目标字节缓冲区，用于存储编码后的字节数据
  private Map<String, Order> keyOrders; // 键的排序顺序映射，存储每个列名对应的排序方向（升序或降序）

  public ByteBuffer encode(Key key) { // 编码键的重载方法，使用默认的空排序映射
    return encode(key, Collections.emptyMap()); // 调用带排序映射的encode方法，传入空映射表示默认升序
  }

  @SuppressFBWarnings("EI_EXPOSE_REP2")
  public ByteBuffer encode(Key key, Map<String, Order> keyOrders) { // 核心编码方法，将键转换为字节数组，支持自定义排序顺序
    this.keyOrders = keyOrders; // 保存键的排序映射，用于后续编码时确定每个列的排序方向
    int length = new KeyBytesEncodedLengthCalculator().calculate(key, keyOrders); // 计算编码后的字节总长度，确保ByteBuffer容量足够
    dst = ByteBuffer.allocate(length); // 根据计算出的长度分配字节缓冲区
    for (Column<?> value : key.getColumns()) { // 遍历键中的所有列，按顺序编码每一列
      value.accept(this); // 使用访问者模式，根据列的具体类型调用对应的visit方法进行编码
    }
    dst.flip(); // 翻转缓冲区，将position重置为0，limit设置为当前位置，准备读取数据
    return dst; // 返回编码后的字节缓冲区
  }

  @Override
  public void visit(BooleanColumn value) { // 访问者方法，处理布尔类型列的编码
    BytesEncoders.BOOLEAN.encode(value, keyOrders.getOrDefault(value.getName(), Order.ASC), dst); // 使用布尔编码器编码，根据列名获取排序方向，默认为升序
  }

  @Override
  public void visit(IntColumn value) { // 访问者方法，处理整数类型列的编码
    BytesEncoders.INT.encode(value, keyOrders.getOrDefault(value.getName(), Order.ASC), dst); // 使用整数编码器编码，根据列名获取排序方向，默认为升序
  }

  @Override
  public void visit(BigIntColumn value) { // 访问者方法，处理长整数类型列的编码
    BytesEncoders.BIGINT.encode(value, keyOrders.getOrDefault(value.getName(), Order.ASC), dst); // 使用长整数编码器编码，根据列名获取排序方向，默认为升序
  }

  @Override
  public void visit(FloatColumn value) { // 访问者方法，处理浮点数类型列的编码
    BytesEncoders.FLOAT.encode(value, keyOrders.getOrDefault(value.getName(), Order.ASC), dst); // 使用浮点数编码器编码，根据列名获取排序方向，默认为升序
  }

  @Override
  public void visit(DoubleColumn value) { // 访问者方法，处理双精度浮点数类型列的编码
    BytesEncoders.DOUBLE.encode(value, keyOrders.getOrDefault(value.getName(), Order.ASC), dst); // 使用双精度浮点数编码器编码，根据列名获取排序方向，默认为升序
  }

  @Override
  public void visit(TextColumn value) { // 访问者方法，处理文本类型列的编码
    BytesEncoders.TEXT.encode(value, keyOrders.getOrDefault(value.getName(), Order.ASC), dst); // 使用文本编码器编码，根据列名获取排序方向，默认为升序
  }

  @Override
  public void visit(BlobColumn value) { // 访问者方法，处理二进制大对象类型列的编码
    BytesEncoders.BLOB.encode(value, keyOrders.getOrDefault(value.getName(), Order.ASC), dst); // 使用二进制大对象编码器编码，根据列名获取排序方向，默认为升序
  }

  @Override
  public void visit(DateColumn column) { // 访问者方法，处理日期类型列的编码
    BytesEncoders.DATE.encode(column, keyOrders.getOrDefault(column.getName(), Order.ASC), dst); // 使用日期编码器编码，根据列名获取排序方向，默认为升序
  }

  @Override
  public void visit(TimeColumn column) { // 访问者方法，处理时间类型列的编码
    BytesEncoders.TIME.encode(column, keyOrders.getOrDefault(column.getName(), Order.ASC), dst); // 使用时间编码器编码，根据列名获取排序方向，默认为升序
  }

  @Override
  public void visit(TimestampColumn column) { // 访问者方法，处理时间戳类型列的编码
    BytesEncoders.TIMESTAMP.encode(
        column, keyOrders.getOrDefault(column.getName(), Order.ASC), dst); // 使用时间戳编码器编码，根据列名获取排序方向，默认为升序
  }

  @Override
  public void visit(TimestampTZColumn column) { // 访问者方法，处理带时区的时间戳类型列的编码
    BytesEncoders.TIMESTAMPTZ.encode(
        column, keyOrders.getOrDefault(column.getName(), Order.ASC), dst); // 使用带时区时间戳编码器编码，根据列名获取排序方向，默认为升序
  }
}
