package com.scalar.db.storage.dynamo;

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
import com.scalar.db.util.TimeRelatedColumnEncodingUtils;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.NotThreadSafe;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

/**
 * A visitor class to bind {@code Value}s to a condition expression
 *
 * @author Yuji Ito
 */
@NotThreadSafe
public final class ValueBinder implements ColumnVisitor { // 访问者模式实现类，用于将ScalarDB的Column值绑定到DynamoDB的条件表达式中，支持将各种数据类型的列值转换为DynamoDB的AttributeValue格式
  private final Map<String, AttributeValue> values; // 存储绑定后的DynamoDB属性值集合，键为参数名（alias + 索引），值为对应的DynamoDB AttributeValue对象
  private final String alias; // 参数名前缀，用于生成DynamoDB条件表达式中的占位符名称（如":v0", ":v1"等）
  private int i; // 计数器，用于为每个绑定的值生成唯一的后缀索引，确保参数名不重复

  public ValueBinder(String alias) { // 构造函数，初始化ValueBinder实例，指定参数名前缀
    this.values = new HashMap<>(); // 初始化存储绑定值的HashMap
    this.alias = alias; // 保存参数名前缀
    this.i = 0; // 初始化计数器为0
  }

  @SuppressFBWarnings("EI_EXPOSE_REP") // 抑制FindBugs警告：直接暴露内部可变对象
  @Nonnull
  public Map<String, AttributeValue> build() { // 构建并返回绑定完成的DynamoDB属性值映射表
    return values; // 返回存储所有绑定值的Map对象
  }

  @Override
  public void visit(BooleanColumn column) { // 访问者方法：处理布尔类型列，将其转换为DynamoDB的AttributeValue
    values.put( // 将转换后的AttributeValue存入values映射
        alias + i, // 生成参数名（前缀+索引）
        column.hasNullValue() // 检查列值是否为null
            ? AttributeValue.builder().nul(true).build() // 如果为null，构建NULL类型的AttributeValue
            : AttributeValue.builder().bool(column.getBooleanValue()).build()); // 如果不为null，构建布尔类型的AttributeValue
    i++; // 计数器递增，为下一个值准备新的索引
  }

  @Override
  public void visit(IntColumn column) { // 访问者方法：处理整数类型列，将其转换为DynamoDB的AttributeValue
    values.put( // 将转换后的AttributeValue存入values映射
        alias + i, // 生成参数名（前缀+索引）
        column.hasNullValue() // 检查列值是否为null
            ? AttributeValue.builder().nul(true).build() // 如果为null，构建NULL类型的AttributeValue
            : AttributeValue.builder().n(String.valueOf(column.getIntValue())).build()); // 如果不为null，将整数转换为字符串并构建数字类型的AttributeValue
    i++; // 计数器递增，为下一个值准备新的索引
  }

  @Override
  public void visit(BigIntColumn column) { // 访问者方法：处理长整数类型列，将其转换为DynamoDB的AttributeValue
    values.put( // 将转换后的AttributeValue存入values映射
        alias + i, // 生成参数名（前缀+索引）
        column.hasNullValue() // 检查列值是否为null
            ? AttributeValue.builder().nul(true).build() // 如果为null，构建NULL类型的AttributeValue
            : AttributeValue.builder().n(String.valueOf(column.getBigIntValue())).build()); // 如果不为null，将长整数转换为字符串并构建数字类型的AttributeValue
    i++; // 计数器递增，为下一个值准备新的索引
  }

  @Override
  public void visit(FloatColumn column) { // 访问者方法：处理浮点数类型列，将其转换为DynamoDB的AttributeValue
    values.put( // 将转换后的AttributeValue存入values映射
        alias + i, // 生成参数名（前缀+索引）
        column.hasNullValue() // 检查列值是否为null
            ? AttributeValue.builder().nul(true).build() // 如果为null，构建NULL类型的AttributeValue
            : AttributeValue.builder().n(String.valueOf(column.getFloatValue())).build()); // 如果不为null，将浮点数转换为字符串并构建数字类型的AttributeValue
    i++; // 计数器递增，为下一个值准备新的索引
  }

  @Override
  public void visit(DoubleColumn column) { // 访问者方法：处理双精度浮点数类型列，将其转换为DynamoDB的AttributeValue
    values.put( // 将转换后的AttributeValue存入values映射
        alias + i, // 生成参数名（前缀+索引）
        column.hasNullValue() // 检查列值是否为null
            ? AttributeValue.builder().nul(true).build() // 如果为null，构建NULL类型的AttributeValue
            : AttributeValue.builder().n(String.valueOf(column.getDoubleValue())).build()); // 如果不为null，将双精度浮点数转换为字符串并构建数字类型的AttributeValue
    i++; // 计数器递增，为下一个值准备新的索引
  }

  @Override
  public void visit(TextColumn column) { // 访问者方法：处理文本类型列，将其转换为DynamoDB的AttributeValue
    if (column.hasNullValue()) { // 检查列值是否为null
      values.put(alias + i, AttributeValue.builder().nul(true).build()); // 如果为null，构建NULL类型的AttributeValue并存入映射
    } else { // 如果不为null
      assert column.getTextValue() != null; // 断言文本值不为null，确保类型安全
      values.put(alias + i, AttributeValue.builder().s(column.getTextValue()).build()); // 构建字符串类型的AttributeValue并存入映射
    }
    i++; // 计数器递增，为下一个值准备新的索引
  }

  @Override
  public void visit(BlobColumn column) { // 访问者方法：处理二进制大对象类型列，将其转换为DynamoDB的AttributeValue
    if (column.hasNullValue()) { // 检查列值是否为null
      values.put(alias + i, AttributeValue.builder().nul(true).build()); // 如果为null，构建NULL类型的AttributeValue并存入映射
    } else { // 如果不为null
      assert column.getBlobValue() != null; // 断言二进制值不为null，确保类型安全
      values.put( // 将转换后的AttributeValue存入values映射
          alias + i, // 生成参数名（前缀+索引）
          AttributeValue.builder().b(SdkBytes.fromByteBuffer(column.getBlobValue())).build()); // 使用SdkBytes包装ByteBuffer并构建二进制类型的AttributeValue
    }
    i++; // 计数器递增，为下一个值准备新的索引
  }

  @Override
  public void visit(DateColumn column) { // 访问者方法：处理日期类型列，将其转换为DynamoDB的AttributeValue
    if (column.hasNullValue()) { // 检查列值是否为null
      values.put(alias + i, AttributeValue.builder().nul(true).build()); // 如果为null，构建NULL类型的AttributeValue并存入映射
    } else { // 如果不为null
      values.put( // 将转换后的AttributeValue存入values映射
          alias + i, // 生成参数名（前缀+索引）
          AttributeValue.builder() // 开始构建AttributeValue
              .n(String.valueOf(TimeRelatedColumnEncodingUtils.encode(column))) // 使用编码工具将日期列编码为数字字符串
              .build()); // 完成构建
    }
    i++; // 计数器递增，为下一个值准备新的索引
  }

  @Override
  public void visit(TimeColumn column) { // 访问者方法：处理时间类型列，将其转换为DynamoDB的AttributeValue
    if (column.hasNullValue()) { // 检查列值是否为null
      values.put(alias + i, AttributeValue.builder().nul(true).build()); // 如果为null，构建NULL类型的AttributeValue并存入映射
    } else { // 如果不为null
      values.put( // 将转换后的AttributeValue存入values映射
          alias + i, // 生成参数名（前缀+索引）
          AttributeValue.builder() // 开始构建AttributeValue
              .n(String.valueOf(TimeRelatedColumnEncodingUtils.encode(column))) // 使用编码工具将时间列编码为数字字符串
              .build()); // 完成构建
    }
    i++; // 计数器递增，为下一个值准备新的索引
  }

  @Override
  public void visit(TimestampColumn column) { // 访问者方法：处理时间戳类型列，将其转换为DynamoDB的AttributeValue
    if (column.hasNullValue()) { // 检查列值是否为null
      values.put(alias + i, AttributeValue.builder().nul(true).build()); // 如果为null，构建NULL类型的AttributeValue并存入映射
    } else { // 如果不为null
      values.put( // 将转换后的AttributeValue存入values映射
          alias + i, // 生成参数名（前缀+索引）
          AttributeValue.builder() // 开始构建AttributeValue
              .n(String.valueOf(TimeRelatedColumnEncodingUtils.encode(column))) // 使用编码工具将时间戳列编码为数字字符串
              .build()); // 完成构建
    }
    i++; // 计数器递增，为下一个值准备新的索引
  }

  @Override
  public void visit(TimestampTZColumn column) { // 访问者方法：处理带时区的时间戳类型列，将其转换为DynamoDB的AttributeValue
    if (column.hasNullValue()) { // 检查列值是否为null
      values.put(alias + i, AttributeValue.builder().nul(true).build()); // 如果为null，构建NULL类型的AttributeValue并存入映射
    } else { // 如果不为null
      values.put( // 将转换后的AttributeValue存入values映射
          alias + i, // 生成参数名（前缀+索引）
          AttributeValue.builder() // 开始构建AttributeValue
              .n(String.valueOf(TimeRelatedColumnEncodingUtils.encode(column))) // 使用编码工具将带时区的时间戳列编码为数字字符串
              .build()); // 完成构建
    }
    i++; // 计数器递增，为下一个值准备新的索引
  }
}
