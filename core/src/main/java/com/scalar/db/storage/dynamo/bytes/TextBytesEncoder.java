package com.scalar.db.storage.dynamo.bytes;

import static com.scalar.db.storage.dynamo.bytes.BytesUtils.mask;

import com.scalar.db.api.Scan.Ordering.Order;
import com.scalar.db.common.CoreError;
import com.scalar.db.io.TextColumn;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe
public class TextBytesEncoder implements BytesEncoder<TextColumn> { // DynamoDB文本类型字节数组编码器，负责将TextColumn类型的数据编码为字节序列，用于DynamoDB存储时的键值排序和比较，实现BytesEncoder接口以支持统一的编码逻辑，线程安全设计支持并发访问
  private static final byte TERM = 0x00; // 文本终止符，用于标记字符串的结束，确保不同长度的字符串在字节比较时能正确区分

  TextBytesEncoder() {} // 默认构造函数，包级私有访问权限，仅允许同包内的工厂类创建实例

  @Override
  public int encodedLength(TextColumn column, Order order) { // 计算文本列编码后的字节长度，参数column为待编码的文本列对象，order为排序顺序（升序或降序），返回编码后的字节数组长度，用于预先分配ByteBuffer空间
    assert column.getValue().isPresent(); // 断言文本列包含有效值，确保column.getValue()不为空，否则抛出AssertionError

    return column.getValue().get().getBytes(StandardCharsets.UTF_8).length + 1; // 返回UTF-8编码的字节长度加1，加1是为终止符TERM预留空间
  }

  @Override
  public void encode(TextColumn column, Order order, ByteBuffer dst) { // 将文本列编码为字节序列并写入目标ByteBuffer，参数column为待编码的文本列，order为排序顺序，dst为目标字节缓冲区，用于存储编码后的字节数据
    assert column.getValue().isPresent(); // 断言文本列包含有效值，确保column.getValue()不为空，否则抛出AssertionError

    String value = column.getValue().get(); // 获取文本列的实际字符串值

    if (value.contains("\u0000")) { // 检查字符串是否包含空字符（0x00），因为0x00用作终止符，如果字符串本身包含该字符会导致编码歧义
      throw new IllegalArgumentException( // 抛出非法参数异常，禁止编码包含0x00的文本值
          CoreError.DYNAMO_ENCODER_CANNOT_ENCODE_TEXT_VALUE_CONTAINING_0X0000.buildMessage()); // 使用核心错误码构建详细的错误消息，说明文本值不能包含0x00
    }

    byte[] bytes = value.getBytes(StandardCharsets.UTF_8); // 将字符串转换为UTF-8编码的字节数组
    for (byte b : bytes) { // 遍历字节数组中的每个字节
      dst.put(mask(b, order)); // 将经过掩码处理的字节写入目标缓冲区，mask函数根据order（升序或降序）对字节进行位反转处理，确保正确的排序顺序
    }
    dst.put(mask(TERM, order)); // 写入终止符，同样经过掩码处理，标记字符串结束，保证字符串比较时不会因长度不同而导致错误结果
  }
}
