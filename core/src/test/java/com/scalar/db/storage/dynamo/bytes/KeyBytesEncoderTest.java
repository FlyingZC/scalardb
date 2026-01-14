package com.scalar.db.storage.dynamo.bytes; // 声明包名，该测试类位于dynamo存储的bytes编码器测试包中

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库，用于编写可读性强的测试断言

import com.google.common.collect.ComparisonChain; // 导入Google Guava的比较链工具，用于链式比较多个字段
import com.google.common.collect.ImmutableList; // 导入Google Guava的不可变列表，用于存储常量集合
import com.google.common.collect.Ordering; // 导入Google Guava的排序工具，用于定义比较规则
import com.google.common.primitives.UnsignedBytes; // 导入Google Guava的无符号字节比较器，用于字节序比较
import com.scalar.db.api.Scan.Ordering.Order; // 导入ScalarDB的扫描排序枚举，定义升序或降序
import com.scalar.db.io.BigIntColumn; // 导入BigInt列类型，用于处理长整型数据
import com.scalar.db.io.BlobColumn; // 导入Blob列类型，用于处理二进制大对象数据
import com.scalar.db.io.BooleanColumn; // 导入Boolean列类型，用于处理布尔型数据
import com.scalar.db.io.Column; // 导入Column基类，表示ScalarDB中的列数据
import com.scalar.db.io.DataType; // 导入数据类型枚举，定义支持的数据类型
import com.scalar.db.io.DoubleColumn; // 导入Double列类型，用于处理双精度浮点数
import com.scalar.db.io.FloatColumn; // 导入Float列类型，用于处理单精度浮点数
import com.scalar.db.io.IntColumn; // 导入Int列类型，用于处理整型数据
import com.scalar.db.io.Key; // 导入Key类，表示ScalarDB中的主键
import com.scalar.db.io.TextColumn; // 导入Text列类型，用于处理文本字符串数据
import java.nio.ByteBuffer; // 导入Java NIO的ByteBuffer，用于字节缓冲区操作
import java.nio.charset.StandardCharsets; // 导入标准字符集，用于字符编码转换
import java.util.ArrayList; // 导入ArrayList，用于动态数组列表
import java.util.Arrays; // 导入Arrays工具类，用于数组操作
import java.util.Comparator; // 导入Comparator接口，用于自定义比较逻辑
import java.util.HashMap; // 导入HashMap，用于存储键值对映射
import java.util.List; // 导入List接口，用于列表集合
import java.util.Map; // 导入Map接口，用于映射集合
import java.util.Objects; // 导入Objects工具类，用于对象操作
import java.util.OptionalDouble; // 导入OptionalDouble，用于可能为空的double值
import java.util.OptionalLong; // 导入OptionalLong，用于可能为空的long值
import java.util.Random; // 导入Random类，用于生成随机数
import java.util.stream.Collectors; // 导入Collectors，用于流式收集操作
import java.util.stream.IntStream; // 导入IntStream，用于int类型的流式操作
import org.apache.commons.lang3.RandomStringUtils; // 导入Apache Commons的随机字符串生成工具
import org.junit.jupiter.api.BeforeAll; // 导入JUnit5的BeforeAll注解，用于测试类初始化
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法

public class KeyBytesEncoderTest { // 测试类：用于测试KeyBytesEncoder的字节编码功能，验证编码后字节序能正确保持原始排序顺序

  private static final String COL1 = "c1"; // 常量：第一列的列名，用于测试多键场景
  private static final String COL2 = "c2"; // 常量：第二列的列名，用于测试多键场景
  private static final String COL3 = "c3"; // 常量：第三列的列名，用于测试三键场景

  private static final int TEXT_MAX_COUNT = 100; // 常量：文本类型数据的最大字符数，用于生成随机测试数据
  private static final int BLOB_MAX_LENGTH = 100; // 常量：Blob类型数据的最大字节数，用于生成随机测试数据

  private static final int ATTEMPT_COUNT = 50; // 常量：每个测试用例的重复执行次数，用于增加测试覆盖率和可靠性
  private static final int KEY_ELEMENT_COUNT = 30; // 常量：每次测试生成的键元素数量，用于构建测试数据集
  private static final Random random = new Random(); // 随机数生成器：用于生成各种类型的随机测试数据
  private static final ImmutableList<Order> ORDERS = ImmutableList.of(Order.ASC, Order.DESC); // 常量列表：包含升序和降序两种排序方式，用于测试不同排序场景
  private static final ImmutableList<DataType> KEY_TYPES = // 常量列表：定义所有支持的键数据类型，用于全面测试不同数据类型的编码
      ImmutableList.of(
          DataType.BOOLEAN, // 布尔类型
          DataType.INT, // 整型
          DataType.BIGINT, // 长整型
          DataType.FLOAT, // 单精度浮点型
          DataType.DOUBLE, // 双精度浮点型
          DataType.TEXT, // 文本类型
          DataType.BLOB); // 二进制大对象类型
  private static long seed; // 静态变量：存储随机数种子，用于复现测试结果和调试

  @BeforeAll // JUnit5注解：在所有测试方法执行前执行一次，用于初始化测试环境
  public static void beforeAll() { // 测试类初始化方法：设置随机数种子并输出，便于复现测试
    seed = System.currentTimeMillis(); // 使用当前时间戳作为随机数种子，确保每次运行都有不同的随机序列
    System.out.println("The seed used in KeyBytesEncoderTest is " + seed); // 输出随机数种子，用于调试和复现问题
  }

  @Test // JUnit5注解：标记此方法为测试方法
  public void encode_SingleKeysGiven_ShouldEncodeProperlyWithPreservingSortOrder() { // 测试方法：验证单键场景下，KeyBytesEncoder编码后的字节序能正确保持原始排序
    random.setSeed(seed); // 重置随机数生成器的种子，确保测试结果可复现
    runTest( // 执行多次测试以增加可靠性
        () -> { // Lambda表达式：定义测试逻辑
          for (DataType col1Type : KEY_TYPES) { // 遍历所有支持的数据类型
            for (Order col1Order : ORDERS) { // 遍历升序和降序两种排序方式
              encode_SingleKeysGiven_ShouldEncodeProperlyWithPreservingSortOrder( // 调用具体的测试方法
                  col1Type, col1Order); // 传入列类型和排序顺序作为参数
            }
          }
        });
  }

  private void encode_SingleKeysGiven_ShouldEncodeProperlyWithPreservingSortOrder( // 私有测试方法：验证单键编码的正确性
      DataType col1Type, Order col1Order) { // 参数：列类型和排序顺序
    // Arrange // 测试准备阶段：构建测试数据

    // Add min and max values and random values // 添加最小值、最大值和随机值以覆盖边界情况和常规情况
    List<Key> target = new ArrayList<>(KEY_ELEMENT_COUNT); // 创建目标键列表，预分配容量以提高性能
    target.add(Key.newBuilder().add(getMinValue(COL1, col1Type)).build()); // 添加该类型的最小值键，测试下边界
    target.add(Key.newBuilder().add(getMaxValue(COL1, col1Type)).build()); // 添加该类型的最大值键，测试上边界
    for (int i = 0; i < KEY_ELEMENT_COUNT - 2; i++) { // 循环生成剩余的随机键
      target.add(Key.newBuilder().add(getRandomValue(COL1, col1Type, col1Order)).build()); // 生成随机值键并添加到列表
    }

    Map<String, Order> keyOrders = new HashMap<>(); // 创建键排序映射，存储每个列的排序顺序
    keyOrders.put(COL1, col1Order); // 将第一列的排序顺序存入映射

    // Act // 测试执行阶段：执行被测试的操作
    List<Key> actual = sortWithKeyBytesEncoder(target, keyOrders); // 使用KeyBytesEncoder编码后的字节序进行排序
    List<Key> expected = // 期望结果：使用Java标准比较器进行排序
        target.stream().sorted(getComparator(keyOrders)).collect(Collectors.toList()); // 流式处理：先按比较器排序，再收集为列表

    // Assert // 测试断言阶段：验证结果是否符合预期
    assertThat(actual).isEqualTo(expected); // 断言：使用KeyBytesEncoder排序的结果应与使用标准比较器排序的结果完全一致
  }

  @Test // JUnit5注解：标记此方法为测试方法
  public void encode_DoubleKeysGiven_ShouldEncodeProperlyWithPreservingSortOrder() { // 测试方法：验证双键场景下，KeyBytesEncoder编码后的字节序能正确保持原始排序
    random.setSeed(seed); // 重置随机数生成器的种子，确保测试结果可复现
    runTest( // 执行多次测试以增加可靠性
        () -> { // Lambda表达式：定义测试逻辑
          for (DataType col1Type : KEY_TYPES) { // 遍历第一列的所有支持数据类型
            // the BLOB type is supported only for the last key // 注释：BLOB类型只能作为最后一个键使用
            if (col1Type == DataType.BLOB) { // 检查是否为BLOB类型
              continue; // 跳过BLOB类型，因为不能作为第一列
            }
            for (DataType col2Type : KEY_TYPES) { // 遍历第二列的所有支持数据类型
              for (Order col1Order : ORDERS) { // 遍历第一列的升序和降序
                for (Order col2Order : ORDERS) { // 遍历第二列的升序和降序
                  encode_DoubleKeysGiven_ShouldEncodeProperlyWithPreservingSortOrder( // 调用具体的测试方法
                      col1Type, col2Type, col1Order, col2Order); // 传入两列的类型和排序顺序
                }
              }
            }
          }
        });
  }

  private void encode_DoubleKeysGiven_ShouldEncodeProperlyWithPreservingSortOrder( // 私有测试方法：验证双键编码的正确性
      DataType col1Type, DataType col2Type, Order col1Order, Order col2Order) { // 参数：两列的类型和各自的排序顺序
    // Arrange // 测试准备阶段：构建测试数据

    // Add min and max values and random values // 添加最小值、最大值和随机值以覆盖边界情况和常规情况
    List<Key> target = new ArrayList<>(KEY_ELEMENT_COUNT); // 创建目标键列表，预分配容量以提高性能
    target.add( // 添加最小值键
        Key.newBuilder().add(getMinValue(COL1, col1Type)).add(getMinValue(COL2, col2Type)).build()); // 构建包含两列最小值的键
    target.add( // 添加最大值键
        Key.newBuilder().add(getMaxValue(COL1, col1Type)).add(getMaxValue(COL2, col2Type)).build()); // 构建包含两列最大值的键
    for (int i = 0; i < KEY_ELEMENT_COUNT - 2; i++) { // 循环生成剩余的随机键
      target.add( // 生成随机值键并添加到列表
          Key.newBuilder() // 使用Builder模式构建键
              .add(getRandomValue(COL1, col1Type, col1Order)) // 添加第一列的随机值
              .add(getRandomValue(COL2, col2Type, col2Order)) // 添加第二列的随机值
              .build()); // 完成键的构建
    }

    Map<String, Order> keyOrders = new HashMap<>(); // 创建键排序映射，存储每个列的排序顺序
    keyOrders.put(COL1, col1Order); // 将第一列的排序顺序存入映射
    keyOrders.put(COL2, col2Order); // 将第二列的排序顺序存入映射

    // Act // 测试执行阶段：执行被测试的操作
    List<Key> actual = sortWithKeyBytesEncoder(target, keyOrders); // 使用KeyBytesEncoder编码后的字节序进行排序
    List<Key> expected = // 期望结果：使用Java标准比较器进行排序
        target.stream().sorted(getComparator(keyOrders)).collect(Collectors.toList()); // 流式处理：先按比较器排序，再收集为列表

    // Assert // 测试断言阶段：验证结果是否符合预期
    assertThat(actual).isEqualTo(expected); // 断言：使用KeyBytesEncoder排序的结果应与使用标准比较器排序的结果完全一致
  }

  @Test // JUnit5注解：标记此方法为测试方法
  public void encode_TripleKeysGiven_ShouldEncodeProperlyWithPreservingSortOrder() { // 测试方法：验证三键场景下，KeyBytesEncoder编码后的字节序能正确保持原始排序
    random.setSeed(seed); // 重置随机数生成器的种子，确保测试结果可复现
    runTest( // 执行多次测试以增加可靠性
        () -> { // Lambda表达式：定义测试逻辑
          for (DataType col1Type : KEY_TYPES) { // 遍历第一列的所有支持数据类型
            // the BLOB type is supported only for the last key // 注释：BLOB类型只能作为最后一个键使用
            if (col1Type == DataType.BLOB) { // 检查是否为BLOB类型
              continue; // 跳过BLOB类型，因为不能作为第一列
            }
            for (DataType col2Type : KEY_TYPES) { // 遍历第二列的所有支持数据类型
              // the BLOB type is supported only for the last key // 注释：BLOB类型只能作为最后一个键使用
              if (col2Type == DataType.BLOB) { // 检查是否为BLOB类型
                continue; // 跳过BLOB类型，因为不能作为第二列
              }
              for (DataType col3Type : KEY_TYPES) { // 遍历第三列的所有支持数据类型
                for (Order col1Order : ORDERS) { // 遍历第一列的升序和降序
                  for (Order col2Order : ORDERS) { // 遍历第二列的升序和降序
                    for (Order col3Order : ORDERS) { // 遍历第三列的升序和降序
                      encode_TripleKeysGiven_ShouldEncodeProperlyWithPreservingSortOrder( // 调用具体的测试方法
                          col1Type, col2Type, col3Type, col1Order, col2Order, col3Order); // 传入三列的类型和各自的排序顺序
                    }
                  }
                }
              }
            }
          }
        });
  }

  private void encode_TripleKeysGiven_ShouldEncodeProperlyWithPreservingSortOrder( // 私有测试方法：验证三键编码的正确性
      DataType col1Type, // 参数：第一列的数据类型
      DataType col2Type, // 参数：第二列的数据类型
      DataType col3Type, // 参数：第三列的数据类型
      Order col1Order, // 参数：第一列的排序顺序
      Order col2Order, // 参数：第二列的排序顺序
      Order col3Order) { // 参数：第三列的排序顺序
    // Arrange // 测试准备阶段：构建测试数据

    // Add min and max values and random values // 添加最小值、最大值和随机值以覆盖边界情况和常规情况
    List<Key> target = new ArrayList<>(KEY_ELEMENT_COUNT); // 创建目标键列表，预分配容量以提高性能
    target.add( // 添加最小值键
        Key.newBuilder() // 使用Builder模式构建键
            .add(getMinValue(COL1, col1Type)) // 添加第一列的最小值
            .add(getMinValue(COL2, col2Type)) // 添加第二列的最小值
            .add(getMinValue(COL3, col3Type)) // 添加第三列的最小值
            .build()); // 完成键的构建
    target.add( // 添加最大值键
        Key.newBuilder() // 使用Builder模式构建键
            .add(getMaxValue(COL1, col1Type)) // 添加第一列的最大值
            .add(getMaxValue(COL2, col2Type)) // 添加第二列的最大值
            .add(getMaxValue(COL3, col3Type)) // 添加第三列的最大值
            .build()); // 完成键的构建
    for (int i = 0; i < KEY_ELEMENT_COUNT - 2; i++) { // 循环生成剩余的随机键
      target.add( // 生成随机值键并添加到列表
          Key.newBuilder() // 使用Builder模式构建键
              .add(getRandomValue(COL1, col1Type, col1Order)) // 添加第一列的随机值
              .add(getRandomValue(COL2, col2Type, col2Order)) // 添加第二列的随机值
              .add(getRandomValue(COL3, col3Type, col3Order)) // 添加第三列的随机值
              .build()); // 完成键的构建
    }

    Map<String, Order> keyOrders = new HashMap<>(); // 创建键排序映射，存储每个列的排序顺序
    keyOrders.put(COL1, col1Order); // 将第一列的排序顺序存入映射
    keyOrders.put(COL2, col2Order); // 将第二列的排序顺序存入映射
    keyOrders.put(COL3, col3Order); // 将第三列的排序顺序存入映射

    // Act // 测试执行阶段：执行被测试的操作
    List<Key> actual = sortWithKeyBytesEncoder(target, keyOrders); // 使用KeyBytesEncoder编码后的字节序进行排序
    List<Key> expected = // 期望结果：使用Java标准比较器进行排序
        target.stream().sorted(getComparator(keyOrders)).collect(Collectors.toList()); // 流式处理：先按比较器排序，再收集为列表

    // Assert // 测试断言阶段：验证结果是否符合预期
    assertThat(actual).isEqualTo(expected); // 断言：使用KeyBytesEncoder排序的结果应与使用标准比较器排序的结果完全一致
  }

  private static void runTest(Runnable test) { // 私有静态方法：执行指定次数的测试以增加可靠性
    IntStream.range(0, ATTEMPT_COUNT).forEach(i -> test.run()); // 使用IntStream生成指定次数的索引，每次执行测试逻辑
  }

  private Column<?> getMinValue(String columnName, DataType dataType) { // 私有方法：根据数据类型生成该类型的最小值列
    switch (dataType) { // 根据数据类型进行分支处理
      case BIGINT: // 长整型
        return BigIntColumn.of(columnName, BigIntColumn.MIN_VALUE); // 返回BigInt的最小值
      case INT: // 整型
        return IntColumn.of(columnName, Integer.MIN_VALUE); // 返回Int的最小值
      case FLOAT: // 单精度浮点型
        return FloatColumn.of(columnName, Float.MIN_VALUE); // 返回Float的最小值
      case DOUBLE: // 双精度浮点型
        return DoubleColumn.of(columnName, Double.MIN_VALUE); // 返回Double的最小值
      case BLOB: // 二进制大对象
        return BlobColumn.of(columnName, new byte[0]); // 返回空字节数组，表示Blob的最小值
      case TEXT: // 文本类型
        return TextColumn.of(columnName, ""); // 返回空字符串，表示Text的最小值
      case BOOLEAN: // 布尔类型
        return BooleanColumn.of(columnName, false); // 返回false，表示Boolean的最小值
      default: // 默认情况
        throw new AssertionError(); // 抛出断言错误，表示遇到不支持的数据类型
    }
  }

  private Column<?> getMaxValue(String columnName, DataType dataType) { // 私有方法：根据数据类型生成该类型的最大值列
    switch (dataType) { // 根据数据类型进行分支处理
      case BIGINT: // 长整型
        return BigIntColumn.of(columnName, BigIntColumn.MAX_VALUE); // 返回BigInt的最大值
      case INT: // 整型
        return IntColumn.of(columnName, Integer.MAX_VALUE); // 返回Int的最大值
      case FLOAT: // 单精度浮点型
        return FloatColumn.of(columnName, Float.MAX_VALUE); // 返回Float的最大值
      case DOUBLE: // 双精度浮点型
        return DoubleColumn.of(columnName, Double.MAX_VALUE); // 返回Double的最大值
      case BLOB: // 二进制大对象
        byte[] blobBytes = new byte[BLOB_MAX_LENGTH]; // 创建指定长度的字节数组
        Arrays.fill(blobBytes, (byte) 0xff); // 用0xff填充数组，表示Blob的最大值
        return BlobColumn.of(columnName, blobBytes); // 返回填充后的Blob列
      case TEXT: // 文本类型
        byte[] textBytes = new byte[TEXT_MAX_COUNT]; // 创建指定长度的字节数组
        Arrays.fill(textBytes, (byte) 0xff); // 用0xff填充数组，表示Text的最大值
        return TextColumn.of(columnName, new String(textBytes, StandardCharsets.UTF_8)); // 将字节数组转换为UTF-8字符串并返回
      case BOOLEAN: // 布尔类型
        return BooleanColumn.of(columnName, true); // 返回true，表示Boolean的最大值
      default: // 默认情况
        throw new AssertionError(); // 抛出断言错误，表示遇到不支持的数据类型
    }
  }

  private static Column<?> getRandomValue(String columnName, DataType dataType, Order order) { // 私有静态方法：根据数据类型和排序顺序生成随机值列
    switch (dataType) { // 根据数据类型进行分支处理
      case BIGINT: // 长整型
        return BigIntColumn.of(columnName, nextBigInt()); // 返回随机生成的BigInt值
      case INT: // 整型
        return IntColumn.of(columnName, random.nextInt()); // 返回随机生成的Int值
      case FLOAT: // 单精度浮点型
        return FloatColumn.of(columnName, nextFloat()); // 返回随机生成的Float值
      case DOUBLE: // 双精度浮点型
        return DoubleColumn.of(columnName, nextDouble()); // 返回随机生成的Double值
      case BLOB: // 二进制大对象
        int length = random.nextInt(BLOB_MAX_LENGTH); // 随机生成Blob的长度
        byte[] bytes = new byte[length]; // 创建指定长度的字节数组
        random.nextBytes(bytes); // 用随机字节填充数组

        // 0x00 bytes not accepted in blob values in DESC order // 注释：降序排序时不接受0x00字节（因为会影响字节序比较）
        if (order == Order.DESC) { // 检查是否为降序
          for (int i = 0; i < bytes.length; i++) { // 遍历所有字节
            if (bytes[i] == 0x00) { // 检查是否为0x00字节
              bytes[i]++; // 将0x00字节递增为0x01，避免影响字节序比较
            }
          }
        }

        return BlobColumn.of(columnName, bytes); // 返回生成的Blob列
      case TEXT: // 文本类型
        int count = random.nextInt(TEXT_MAX_COUNT); // 随机生成文本的字符数
        return TextColumn.of( // 返回随机生成的Text列
            columnName, RandomStringUtils.random(count, 0, 0, true, true, null, random)); // 使用RandomStringUtils生成随机字符串
      case BOOLEAN: // 布尔类型
        return BooleanColumn.of(columnName, random.nextBoolean()); // 返回随机生成的Boolean值
      default: // 默认情况
        throw new AssertionError(); // 抛出断言错误，表示遇到不支持的数据类型
    }
  }

  private static long nextBigInt() { // 私有静态方法：生成指定范围内的随机长整型数值
    OptionalLong randomLong = // 使用random.longs生成随机长整型流
        random.longs(BigIntColumn.MIN_VALUE, (BigIntColumn.MAX_VALUE + 1)).limit(1).findFirst(); // 限制生成1个值并获取第一个
    return randomLong.orElse(0); // 如果没有值则返回0，否则返回生成的随机长整型
  }

  private static float nextFloat() { // 私有静态方法：生成指定范围内的随机单精度浮点数
    OptionalDouble randomDouble = // 使用random.doubles生成随机双精度浮点数流
        random.doubles(Float.MIN_VALUE, Float.MAX_VALUE).limit(1).findFirst(); // 限制生成1个值并获取第一个
    return (float) randomDouble.orElse(0.0d); // 如果没有值则返回0.0，否则转换为float并返回
  }

  private static double nextDouble() { // 私有静态方法：生成指定范围内的随机双精度浮点数
    OptionalDouble randomDouble = // 使用random.doubles生成随机双精度浮点数流
        random.doubles(Double.MIN_VALUE, Double.MAX_VALUE).limit(1).findFirst(); // 限制生成1个值并获取第一个
    return randomDouble.orElse(0.0d); // 如果没有值则返回0.0，否则返回生成的随机双精度浮点数
  }

  private static List<Key> sortWithKeyBytesEncoder(List<Key> target, Map<String, Order> keyOrders) { // 私有静态方法：使用KeyBytesEncoder编码后的字节序对键进行排序
    List<Element> list = new ArrayList<>(); // 创建Element列表，用于存储编码后的键和原始键的映射
    for (Key key : target) { // 遍历所有目标键
      ByteBuffer byteBuffer = new KeyBytesEncoder().encode(key, keyOrders); // 使用KeyBytesEncoder将键编码为字节缓冲区
      list.add(new Element(byteBuffer, key)); // 创建Element对象并添加到列表中
    }
    return list.stream().sorted().map(e -> e.key).collect(Collectors.toList()); // 流式处理：按字节序排序，然后提取原始键并收集为列表
  }

  private static Comparator<Key> getComparator(Map<String, Order> keyOrders) { // 私有静态方法：根据键排序映射创建比较器，用于生成期望的排序结果
    return (o1, o2) -> { // Lambda表达式：定义两个键的比较逻辑
      if (o1.size() != o2.size()) { // 检查两个键的大小是否相同
        throw new IllegalArgumentException("The key size is different"); // 抛出异常，键大小不同无法比较
      }

      ComparisonChain comparisonChain = ComparisonChain.start(); // 创建比较链，用于链式比较多个字段
      for (int i = 0; i < o1.size(); i++) { // 遍历键的所有列
        Column<?> left = o1.getColumns().get(i); // 获取第一个键的第i列
        Column<?> right = o2.getColumns().get(i); // 获取第二个键的第i列
        if (!left.getName().equals(right.getName())) { // 检查列名是否相同
          throw new IllegalArgumentException("The value name is different"); // 抛出异常，列名不同无法比较
        }
        Order order = keyOrders.get(left.getName()); // 获取该列的排序顺序
        comparisonChain = // 根据排序顺序比较两列
            comparisonChain.compare( // 使用比较链进行比较
                left, // 第一个键的列
                right, // 第二个键的列
                order == Order.ASC ? Ordering.natural() : Ordering.natural().reverse()); // 升序使用自然排序，降序使用反向自然排序
      }
      return comparisonChain.result(); // 返回比较链的最终结果
    };
  }

  private static class Element implements Comparable<Element> { // 私有静态内部类：封装编码后的字节数组和原始键，用于排序比较
    public final byte[] encodedBytes; // 公共常量：存储KeyBytesEncoder编码后的字节数组
    public final Key key; // 公共常量：存储原始的Key对象

    public Element(ByteBuffer byteBuffer, Key key) { // 构造方法：初始化Element对象
      byte[] bytes = new byte[byteBuffer.remaining()]; // 创建与缓冲区剩余长度相同的字节数组
      byteBuffer.get(bytes); // 将缓冲区中的字节复制到数组中
      this.encodedBytes = bytes; // 保存编码后的字节数组
      this.key = key; // 保存原始键
    }

    @Override // 重写接口方法
    public int compareTo(Element o) { // 实现Comparable接口的compareTo方法，用于定义Element的排序规则
      return UnsignedBytes.lexicographicalComparator().compare(encodedBytes, o.encodedBytes); // 使用无符号字节的字典序比较器比较字节数组
    }

    @Override // 重写Object方法
    public boolean equals(Object o) { // 重写equals方法，用于判断两个Element对象是否相等
      if (this == o) { // 检查是否为同一对象引用
        return true; // 同一对象引用则相等
      }
      if (!(o instanceof Element)) { // 检查是否为Element类型
        return false; // 不是Element类型则不相等
      }
      Element element = (Element) o; // 类型转换
      return Arrays.equals(encodedBytes, element.encodedBytes) && key.equals(element.key); // 比较编码后的字节数组和原始键是否都相等
    }

    @Override // 重写Object方法
    public int hashCode() { // 重写hashCode方法，用于支持基于哈希的集合操作
      int result = Objects.hash(key); // 基于原始键计算哈希码
      result = 31 * result + Arrays.hashCode(encodedBytes); // 结合编码后字节数组的哈希码计算最终哈希码
      return result; // 返回计算得到的哈希码
    }
  }
}