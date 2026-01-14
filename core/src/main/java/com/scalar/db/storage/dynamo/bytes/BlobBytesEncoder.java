package com.scalar.db.storage.dynamo.bytes;

import static com.scalar.db.storage.dynamo.bytes.BytesUtils.mask;

import com.scalar.db.api.Scan.Ordering.Order;
import com.scalar.db.common.CoreError;
import com.scalar.db.io.BlobColumn;
import java.nio.ByteBuffer;
import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe // 标记该类为线程安全的，可以在多线程环境下安全使用
public class BlobBytesEncoder implements BytesEncoder<BlobColumn> { // Blob类型的字节编码器，实现了BytesEncoder接口，用于在DynamoDB存储中处理BlobColumn类型的编码操作

  private static final byte TERM = (byte) 0x00; // 终止字节，用于标记Blob值的结束，值为0x00，在降序编码中用于保持排序顺序
  private static final byte MASKED_TERM = (byte) 0xff; // 掩码后的终止字节，值为0xff，用于降序排列时的终止标记

  BlobBytesEncoder() {} // 默认构造函数，包级私有，用于创建BlobBytesEncoder实例

  @Override // 重写BytesEncoder接口的方法
  public int encodedLength(BlobColumn column, Order order) { // 计算BlobColumn编码后的字节长度，参数为BlobColumn和排序顺序，返回编码后的字节长度
    assert column.getBlobValueAsBytes() != null; // 断言BlobColumn的字节数组不为null，确保数据有效性

    return column.getBlobValueAsBytes().length + (order == Order.ASC ? 0 : 1); // 返回编码后的长度：升序时为原始字节长度，降序时需要额外添加1个终止字节
  }

  @Override // 重写BytesEncoder接口的方法
  public void encode(BlobColumn column, Order order, ByteBuffer dst) { // 将BlobColumn编码到目标ByteBuffer中，参数为BlobColumn、排序顺序和目标ByteBuffer
    assert column.getBlobValueAsBytes() != null; // 断言BlobColumn的字节数组不为null，确保数据有效性

    byte[] value = column.getBlobValueAsBytes(); // 获取BlobColumn的字节数组值

    if (order == Order.DESC) { // 如果是降序排列
      for (byte b : value) { // 遍历字节数组中的每个字节
        if (b == TERM) { // 检查字节是否为终止字节0x00
          throw new IllegalArgumentException( // 如果包含0x00字节，抛出非法参数异常
              CoreError.DYNAMO_ENCODER_0X00_BYTES_NOT_ACCEPTED_IN_BLOB_VALUES_IN_DESC_ORDER // 使用核心错误信息
                  .buildMessage()); // 构建错误消息
        }
      }
    }

    for (byte b : value) { // 遍历字节数组中的每个字节
      dst.put(mask(b, order)); // 将掩码处理后的字节写入目标ByteBuffer，根据排序顺序进行掩码转换
    }
    if (order == Order.DESC) { // 如果是降序排列
      // DESC ordered BlobValue requires a termination bit to preserve the sort order // 降序排列的Blob值需要一个终止位来保持排序顺序
      dst.put(MASKED_TERM); // 在末尾写入掩码后的终止字节0xff，确保降序排序的正确性
    }
  }
}