package com.scalar.db.storage.objectstorage;

import com.scalar.db.io.BigIntColumn;
import com.scalar.db.io.BlobColumn;
import com.scalar.db.io.BooleanColumn;
import com.scalar.db.io.Column;
import com.scalar.db.io.DataType;
import com.scalar.db.io.DateColumn;
import com.scalar.db.io.DoubleColumn;
import com.scalar.db.io.FloatColumn;
import com.scalar.db.io.IntColumn;
import com.scalar.db.io.TextColumn;
import com.scalar.db.io.TimeColumn;
import com.scalar.db.io.TimestampColumn;
import com.scalar.db.io.TimestampTZColumn;
import com.scalar.db.util.TimeRelatedColumnEncodingUtils;
import java.util.Base64;
import javax.annotation.Nullable;

public class ColumnValueMapper { // 列值映射器：负责将Object Storage记录中的原始值转换为ScalarDB框架中的Column对象，是Object Storage存储适配器的核心数据转换组件
  public static Column<?> convert(@Nullable Object recordValue, String name, DataType dataType) { // 静态转换方法：将Object Storage记录值根据指定数据类型转换为对应的Column对象，recordValue为原始记录值，name为列名，dataType为目标数据类型
    switch (dataType) { // 根据数据类型进行分支处理
      case BOOLEAN: // 布尔类型处理分支
        return recordValue == null // 判断记录值是否为空
            ? BooleanColumn.ofNull(name) // 如果为空，返回包含NULL值的布尔列
            : BooleanColumn.of(name, (boolean) recordValue); // 如果不为空，将记录值转换为布尔类型并创建布尔列
      case INT: // 整数类型处理分支
        return recordValue == null // 判断记录值是否为空
            ? IntColumn.ofNull(name) // 如果为空，返回包含NULL值的整数列
            : IntColumn.of(name, ((Number) recordValue).intValue()); // 如果不为空，将记录值转换为整数类型（通过Number接口）并创建整数列
      case BIGINT: // 长整数类型处理分支
        return recordValue == null // 判断记录值是否为空
            ? BigIntColumn.ofNull(name) // 如果为空，返回包含NULL值的长整数列
            : BigIntColumn.of(name, ((Number) recordValue).longValue()); // 如果不为空，将记录值转换为长整数类型并创建长整数列
      case FLOAT: // 浮点数类型处理分支
        return recordValue == null // 判断记录值是否为空
            ? FloatColumn.ofNull(name) // 如果为空，返回包含NULL值的浮点数列
            : FloatColumn.of(name, ((Number) recordValue).floatValue()); // 如果不为空，将记录值转换为浮点数类型并创建浮点数列
      case DOUBLE: // 双精度浮点数类型处理分支
        return recordValue == null // 判断记录值是否为空
            ? DoubleColumn.ofNull(name) // 如果为空，返回包含NULL值的双精度浮点数列
            : DoubleColumn.of(name, ((Number) recordValue).doubleValue()); // 如果不为空，将记录值转换为双精度浮点数类型并创建双精度浮点数列
      case TEXT: // 文本类型处理分支
        return recordValue == null // 判断记录值是否为空
            ? TextColumn.ofNull(name) // 如果为空，返回包含NULL值的文本列
            : TextColumn.of(name, (String) recordValue); // 如果不为空，将记录值转换为字符串类型并创建文本列
      case BLOB: // 二进制大对象类型处理分支
        return recordValue == null // 判断记录值是否为空
            ? BlobColumn.ofNull(name) // 如果为空，返回包含NULL值的二进制列
            : BlobColumn.of(name, Base64.getDecoder().decode((String) recordValue)); // 如果不为空，将记录值（Base64编码的字符串）解码为字节数组并创建二进制列
      case DATE: // 日期类型处理分支
        return recordValue == null // 判断记录值是否为空
            ? DateColumn.ofNull(name) // 如果为空，返回包含NULL值的日期列
            : DateColumn.of( // 如果不为空，创建日期列
                name, TimeRelatedColumnEncodingUtils.decodeDate(((Number) recordValue).intValue())); // 将记录值（整数编码）解码为日期对象并创建日期列
      case TIME: // 时间类型处理分支
        return recordValue == null // 判断记录值是否为空
            ? TimeColumn.ofNull(name) // 如果为空，返回包含NULL值的时间列
            : TimeColumn.of( // 如果不为空，创建时间列
                name,
                TimeRelatedColumnEncodingUtils.decodeTime(((Number) recordValue).longValue())); // 将记录值（长整数编码）解码为时间对象并创建时间列
      case TIMESTAMP: // 时间戳类型处理分支
        return recordValue == null // 判断记录值是否为空
            ? TimestampColumn.ofNull(name) // 如果为空，返回包含NULL值的时间戳列
            : TimestampColumn.of( // 如果不为空，创建时间戳列
                name,
                TimeRelatedColumnEncodingUtils.decodeTimestamp(((Number) recordValue).longValue())); // 将记录值（长整数编码）解码为时间戳对象并创建时间戳列
      case TIMESTAMPTZ: // 带时区的时间戳类型处理分支
        return recordValue == null // 判断记录值是否为空
            ? TimestampTZColumn.ofNull(name) // 如果为空，返回包含NULL值的带时区时间戳列
            : TimestampTZColumn.of( // 如果不为空，创建带时区时间戳列
                name,
                TimeRelatedColumnEncodingUtils.decodeTimestampTZ( // 将记录值（长整数编码）解码为带时区时间戳对象并创建带时区时间戳列
                    ((Number) recordValue).longValue()));
      default: // 默认分支，处理未知数据类型
        throw new AssertionError(); // 抛出断言错误，表示遇到了不支持的数据类型
    }
  }
}
