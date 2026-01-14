package com.scalar.db.storage.dynamo.bytes; // dynamo存储模块的字节编码相关类所在的包

import com.scalar.db.api.Scan.Ordering.Order; // 导入扫描操作的排序方向枚举类型
import com.scalar.db.io.BigIntColumn; // 导入大整数列类型
import com.scalar.db.io.BlobColumn; // 导入二进制大对象列类型
import com.scalar.db.io.BooleanColumn; // 导入布尔值列类型
import com.scalar.db.io.Column; // 导入列的基类
import com.scalar.db.io.ColumnVisitor; // 导入列访问者接口，用于访问不同类型的列
import com.scalar.db.io.DateColumn; // 导入日期列类型
import com.scalar.db.io.DoubleColumn; // 导入双精度浮点数列类型
import com.scalar.db.io.FloatColumn; // 导入单精度浮点数列类型
import com.scalar.db.io.IntColumn; // 导入整数列类型
import com.scalar.db.io.Key; // 导入键类型，表示主键或分区键
import com.scalar.db.io.TextColumn; // 导入文本列类型
import com.scalar.db.io.TimeColumn; // 导入时间列类型
import com.scalar.db.io.TimestampColumn; // 导入时间戳列类型
import com.scalar.db.io.TimestampTZColumn; // 导入带时区的时间戳列类型
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings; // 导入FindBugs注解，用于抑制警告
import java.util.Map; // 导入Map接口
import javax.annotation.concurrent.NotThreadSafe; // 导入并发注解，标记类为非线程安全

@NotThreadSafe // 标记该类不是线程安全的，多线程环境下使用需要外部同步
public class KeyBytesEncodedLengthCalculator implements ColumnVisitor { // 计算键对象编码为字节后的长度，实现了列访问者接口以便遍历不同类型的列

  private int length; // 记录计算出的字节总长度
  private Map<String, Order> keyOrders; // 存储键中每个列的排序方向（升序或降序），用于影响字节编码方式

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs关于暴露可变内部状态的警告
  public int calculate(Key key, Map<String, Order> keyOrders) { // 计算指定键对象编码为字节后的总长度，参数为键对象和列名到排序方向的映射
    this.keyOrders = keyOrders; // 保存键的排序方向映射到成员变量
    for (Column<?> column : key.getColumns()) { // 遍历键中的所有列
      column.accept(this); // 通过访问者模式调用当前计算器的对应visit方法，累加该列编码后的字节长度
    }
    return length; // 返回计算得到的总字节长度
  }

  @Override
  public void visit(BooleanColumn value) { // 访问布尔值列的实现，计算该列编码后的字节长度并累加到总长度
    length +=
        BytesEncoders.BOOLEAN.encodedLength( // 调用布尔值编码器的encodedLength方法计算编码长度
            value, keyOrders.getOrDefault(value.getName(), Order.ASC)); // 获取该列的排序方向，默认为升序ASC
  }

  @Override
  public void visit(IntColumn value) { // 访问整数列的实现，计算该列编码后的字节长度并累加到总长度
    length +=
        BytesEncoders.INT.encodedLength(value, keyOrders.getOrDefault(value.getName(), Order.ASC)); // 调用整数编码器的encodedLength方法计算编码长度，使用该列的排序方向（默认升序）
  }

  @Override
  public void visit(BigIntColumn value) { // 访问大整数列的实现，计算该列编码后的字节长度并累加到总长度
    length +=
        BytesEncoders.BIGINT.encodedLength( // 调用大整数编码器的encodedLength方法计算编码长度
            value, keyOrders.getOrDefault(value.getName(), Order.ASC)); // 获取该列的排序方向，默认为升序ASC
  }

  @Override
  public void visit(FloatColumn value) { // 访问单精度浮点数列的实现，计算该列编码后的字节长度并累加到总长度
    length +=
        BytesEncoders.FLOAT.encodedLength( // 调用浮点数编码器的encodedLength方法计算编码长度
            value, keyOrders.getOrDefault(value.getName(), Order.ASC)); // 获取该列的排序方向，默认为升序ASC
  }

  @Override
  public void visit(DoubleColumn value) { // 访问双精度浮点数列的实现，计算该列编码后的字节长度并累加到总长度
    length +=
        BytesEncoders.DOUBLE.encodedLength( // 调用双精度浮点数编码器的encodedLength方法计算编码长度
            value, keyOrders.getOrDefault(value.getName(), Order.ASC)); // 获取该列的排序方向，默认为升序ASC
  }

  @Override
  public void visit(TextColumn value) { // 访问文本列的实现，计算该列编码后的字节长度并累加到总长度
    length +=
        BytesEncoders.TEXT.encodedLength(value, keyOrders.getOrDefault(value.getName(), Order.ASC)); // 调用文本编码器的encodedLength方法计算编码长度，使用该列的排序方向（默认升序）
  }

  @Override
  public void visit(BlobColumn value) { // 访问二进制大对象列的实现，计算该列编码后的字节长度并累加到总长度
    length +=
        BytesEncoders.BLOB.encodedLength(value, keyOrders.getOrDefault(value.getName(), Order.ASC)); // 调用二进制对象编码器的encodedLength方法计算编码长度，使用该列的排序方向（默认升序）
  }

  @Override
  public void visit(DateColumn column) { // 访问日期列的实现，计算该列编码后的字节长度并累加到总长度
    length +=
        BytesEncoders.DATE.encodedLength( // 调用日期编码器的encodedLength方法计算编码长度
            column, keyOrders.getOrDefault(column.getName(), Order.ASC)); // 获取该列的排序方向，默认为升序ASC
  }

  @Override
  public void visit(TimeColumn column) { // 访问时间列的实现，计算该列编码后的字节长度并累加到总长度
    length +=
        BytesEncoders.TIME.encodedLength( // 调用时间编码器的encodedLength方法计算编码长度
            column, keyOrders.getOrDefault(column.getName(), Order.ASC)); // 获取该列的排序方向，默认为升序ASC
  }

  @Override
  public void visit(TimestampColumn column) { // 访问时间戳列的实现，计算该列编码后的字节长度并累加到总长度
    length +=
        BytesEncoders.TIMESTAMP.encodedLength( // 调用时间戳编码器的encodedLength方法计算编码长度
            column, keyOrders.getOrDefault(column.getName(), Order.ASC)); // 获取该列的排序方向，默认为升序ASC
  }

  @Override
  public void visit(TimestampTZColumn column) { // 访问带时区的时间戳列的实现，计算该列编码后的字节长度并累加到总长度
    length +=
        BytesEncoders.TIMESTAMPTZ.encodedLength( // 调用带时区时间戳编码器的encodedLength方法计算编码长度
            column, keyOrders.getOrDefault(column.getName(), Order.ASC)); // 获取该列的排序方向，默认为升序ASC
  }
}