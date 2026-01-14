package com.scalar.db.storage.dynamo.bytes;

import static com.scalar.db.storage.dynamo.bytes.BytesUtils.mask;

import com.scalar.db.api.Scan.Ordering.Order;
import com.scalar.db.io.BooleanColumn;
import java.nio.ByteBuffer;
import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe // 标记该类为线程安全的，表示可以在多线程环境下安全使用
public class BooleanBytesEncoder implements BytesEncoder<BooleanColumn> { // Boolean类型的字节编码器，实现BytesEncoder接口，用于将BooleanColumn编码为字节序列，在DynamoDB存储适配器中负责布尔值的序列化
  private static final byte FALSE = 0x00; // 定义false值的字节表示，使用0x00（二进制00000000）表示布尔false
  private static final byte TRUE = 0x01; // 定义true值的字节表示，使用0x01（二进制00000001）表示布尔true

  BooleanBytesEncoder() {} // 私有构造函数，限制实例化方式，通常通过工厂或依赖注入创建实例

  @Override // 重写BytesEncoder接口方法，计算编码后的字节长度
  public int encodedLength(BooleanColumn column, Order order) { // 获取BooleanColumn编码后的字节长度，参数column为要编码的布尔列，order为扫描排序顺序（用于影响字节掩码）
    return 1; // 返回1，因为布尔值编码后固定占用1个字节
  }

  @Override // 重写BytesEncoder接口方法，执行实际的编码操作
  public void encode(BooleanColumn column, Order order, ByteBuffer dst) { // 将BooleanColumn编码为字节并写入目标ByteBuffer，参数column为要编码的布尔列，order为扫描排序顺序，dst为目标字节缓冲区
    assert !column.hasNullValue(); // 断言列值不为null，确保在编码前已经处理了null值情况，避免空指针异常

    boolean b = column.getBooleanValue(); // 从BooleanColumn中提取布尔值，获取实际需要编码的true或false值
    dst.put(mask(b ? TRUE : FALSE, order)); // 根据布尔值选择TRUE或FALSE字节，应用mask函数根据排序顺序进行字节掩码处理，然后将结果字节写入目标ByteBuffer
  }
}
