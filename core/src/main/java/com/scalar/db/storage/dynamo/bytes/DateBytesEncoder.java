package com.scalar.db.storage.dynamo.bytes; // 声明包名，表示该类属于DynamoDB存储实现的字节编码子包

import static com.scalar.db.storage.dynamo.bytes.BytesUtils.encodeInt; // 静态导入BytesUtils的encodeInt方法，用于将整数编码为字节数组

import com.scalar.db.api.Scan.Ordering.Order; // 导入Scan排序枚举，用于指定编码时的排序顺序（升序或降序）
import com.scalar.db.io.DateColumn; // 导入DateColumn类，表示日期类型的列数据
import com.scalar.db.util.TimeRelatedColumnEncodingUtils; // 导入时间相关列编码工具类，提供日期编码的核心逻辑
import java.nio.ByteBuffer; // 导入ByteBuffer类，用于高效的字节缓冲区操作
import javax.annotation.concurrent.ThreadSafe; // 导入线程安全注解，标记该类是线程安全的

@ThreadSafe // 标记该类为线程安全，允许多线程并发调用其方法
public class DateBytesEncoder implements BytesEncoder<DateColumn> { // 定义DateBytesEncoder类，实现BytesEncoder接口，专门负责DateColumn到字节数组的编码转换

  DateBytesEncoder() {} // 包级私有构造函数，限制实例化范围，通常通过工厂方法或依赖注入获取实例

  @Override // 重写接口方法，计算DateColumn编码后的字节长度
  public int encodedLength(DateColumn column, Order order) { // 方法接收DateColumn对象和排序顺序，返回编码后的字节长度
    assert column.getValue().isPresent(); // 断言确保column包含有效值，否则抛出AssertionError，用于防御性编程

    return 4; // 返回固定长度4字节，因为日期编码为整数后占用4个字节（int类型）
  } // 方法结束

  @Override // 重写接口方法，将DateColumn编码为字节数组并写入目标ByteBuffer
  public void encode(DateColumn column, Order order, ByteBuffer dst) { // 方法接收DateColumn对象、排序顺序和目标ByteBuffer，执行编码写入操作
    assert column.getValue().isPresent(); // 断言确保column包含有效值，否则抛出AssertionError，用于防御性编程

    int value = TimeRelatedColumnEncodingUtils.encode(column); // 调用时间编码工具类将DateColumn转换为整数表示，该整数保留了日期的语义信息
    encodeInt(value, order, dst); // 调用BytesUtils工具方法将整数按照指定的排序顺序编码为4字节并写入目标ByteBuffer
  } // 方法结束
} // 类定义结束
