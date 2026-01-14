package com.scalar.db.storage.dynamo.bytes; // DynamoDB字节编码工具包

import static com.scalar.db.storage.dynamo.bytes.BytesUtils.encodeLong; // 导入长整型编码工具方法

import com.scalar.db.api.Scan.Ordering.Order; // 导入排序方向枚举（升序或降序）
import com.scalar.db.io.TimeColumn; // 导入Time类型列定义
import com.scalar.db.util.TimeRelatedColumnEncodingUtils; // 导入时间相关列编码工具
import java.nio.ByteBuffer; // 导入字节缓冲区，用于存储编码后的二进制数据
import javax.annotation.concurrent.ThreadSafe; // 导入线程安全注解，表示该类可以在多线程环境下安全使用

@ThreadSafe // 标记该类为线程安全类，可以在多线程环境下并发使用
public class TimeBytesEncoder implements BytesEncoder<TimeColumn> { // Time类型列的字节编码器实现类，负责将TimeColumn对象编码为DynamoDB可存储的字节数组

  TimeBytesEncoder() {} // 私有构造函数，防止外部直接实例化，通常通过工厂方法或依赖注入获取实例

  @Override // 重写BytesEncoder接口的方法，计算编码后的字节长度
  public int encodedLength(TimeColumn column, Order order) { // 计算TimeColumn编码后的字节长度，参数为时间列对象和排序方向
    assert column.getValue().isPresent(); // 断言列值必须存在，确保在进行编码前列值不为空

    return 8; // 返回固定长度8字节，因为Time类型编码为long类型，占用8个字节
  }

  @Override // 重写BytesEncoder接口的方法，执行实际的编码操作
  public void encode(TimeColumn column, Order order, ByteBuffer dst) { // 将TimeColumn对象编码为字节并写入目标ByteBuffer，参数为时间列、排序方向和目标缓冲区
    assert !column.hasNullValue(); // 断言列值不能为null，确保在进行编码前列值有效

    long value = TimeRelatedColumnEncodingUtils.encode(column); // 使用时间编码工具将TimeColumn对象转换为long类型的数值表示
    encodeLong(value, order, dst); // 将long值按照指定的排序方向编码并写入目标ByteBuffer缓冲区
  } // 类结束
}