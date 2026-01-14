package com.scalar.db.storage.dynamo.bytes;

public final class BytesEncoders { // 字节编码器工厂类，为 DynamoDB 存储提供各种数据类型的字节编码器实例，用于将 ScalarDB 的数据类型转换为 DynamoDB 可存储的字节格式
  public static final BooleanBytesEncoder BOOLEAN = new BooleanBytesEncoder(); // 布尔类型字节编码器实例，用于编码 Boolean 类型数据
  public static final IntBytesEncoder INT = new IntBytesEncoder(); // 整数类型字节编码器实例，用于编码 Int 类型数据
  public static final BigIntBytesEncoder BIGINT = new BigIntBytesEncoder(); // 大整数类型字节编码器实例，用于编码 BigInt 类型数据
  public static final FloatBytesEncoder FLOAT = new FloatBytesEncoder(); // 单精度浮点类型字节编码器实例，用于编码 Float 类型数据
  public static final DoubleBytesEncoder DOUBLE = new DoubleBytesEncoder(); // 双精度浮点类型字节编码器实例，用于编码 Double 类型数据
  public static final TextBytesEncoder TEXT = new TextBytesEncoder(); // 文本类型字节编码器实例，用于编码 Text 类型数据
  public static final BlobBytesEncoder BLOB = new BlobBytesEncoder(); // 二进制大对象类型字节编码器实例，用于编码 Blob 类型数据
  public static final DateBytesEncoder DATE = new DateBytesEncoder(); // 日期类型字节编码器实例，用于编码 Date 类型数据
  public static final TimeBytesEncoder TIME = new TimeBytesEncoder(); // 时间类型字节编码器实例，用于编码 Time 类型数据
  public static final TimestampBytesEncoder TIMESTAMP = new TimestampBytesEncoder(); // 时间戳类型字节编码器实例，用于编码 Timestamp 类型数据
  public static final TimestampTZBytesEncoder TIMESTAMPTZ = new TimestampTZBytesEncoder(); // 带时区的时间戳类型字节编码器实例，用于编码 TimestampTZ 类型数据
}
