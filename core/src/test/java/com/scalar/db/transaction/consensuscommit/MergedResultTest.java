package com.scalar.db.transaction.consensuscommit; // 测试类所在的包路径，属于共识提交事务模块的测试包

import static org.assertj.core.api.Assertions.assertThat; // 静态导入AssertJ断言库，用于编写测试断言

import com.google.common.collect.ImmutableMap; // 导入Google Guava的不可变Map工具类
import com.scalar.db.api.Put; // 导入Put操作接口，用于数据插入或更新
import com.scalar.db.api.Result; // 导入Result接口，表示查询结果
import com.scalar.db.api.TableMetadata; // 导入表元数据接口，描述表结构
import com.scalar.db.api.TransactionState; // 导入事务状态枚举，表示事务的当前状态
import com.scalar.db.common.ResultImpl; // 导入Result接口的默认实现类
import com.scalar.db.io.BigIntColumn; // 导入BigIntColumn类，表示大整数列
import com.scalar.db.io.BigIntValue; // 导入BigIntValue类，表示大整数值
import com.scalar.db.io.Column; // 导入Column接口，表示数据库列
import com.scalar.db.io.DataType; // 导入DataType枚举，定义支持的数据类型
import com.scalar.db.io.IntColumn; // 导入IntColumn类，表示整数列
import com.scalar.db.io.IntValue; // 导入IntValue类，表示整数值
import com.scalar.db.io.Key; // 导入Key类，表示主键
import com.scalar.db.io.TextColumn; // 导入TextColumn类，表示文本列
import com.scalar.db.io.TextValue; // 导入TextValue类，表示文本值
import com.scalar.db.io.Value; // 导入Value接口，表示列值
import java.util.Arrays; // 导入Arrays工具类
import java.util.Collections; // 导入Collections工具类
import java.util.HashSet; // 导入HashSet集合类
import java.util.Map; // 导入Map接口
import java.util.Optional; // 导入Optional容器类，用于可能为null的值
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class MergedResultTest { // 测试类，用于验证MergedResult类的功能，MergedResult用于合并Put操作和已有Result的结果

  private static final String ANY_ID_1 = "id1"; // 静态常量：第一个事务ID
  private static final String ANY_ID_2 = "id2"; // 静态常量：第二个事务ID
  private static final long ANY_TIME_1 = 100; // 静态常量：第一个时间戳
  private static final long ANY_TIME_2 = 200; // 静态常量：第二个时间戳
  private static final long ANY_TIME_3 = 300; // 静态常量：第三个时间戳
  private static final long ANY_TIME_4 = 400; // 静态常量：第四个时间戳
  private static final String ANY_NAME_1 = "name1"; // 静态常量：第一个列名
  private static final String ANY_NAME_2 = "name2"; // 静态常量：第二个列名
  private static final String ANY_NAME_3 = "name3"; // 静态常量：第三个列名
  private static final String ANY_NAME_4 = "name4"; // 静态常量：第四个列名
  private static final String ANY_TEXT_1 = "text1"; // 静态常量：第一个文本值
  private static final String ANY_TEXT_2 = "text2"; // 静态常量：第二个文本值
  private static final String ANY_TEXT_3 = "text3"; // 静态常量：第三个文本值
  private static final String ANY_TEXT_4 = "text4"; // 静态常量：第四个文本值
  private static final int ANY_INT_1 = 100; // 静态常量：第一个整数值
  private static final int ANY_INT_2 = 200; // 静态常量：第二个整数值
  private static final int ANY_INT_3 = 300; // 静态常量：第三个整数值
  private static final int ANY_VERSION_1 = 1; // 静态常量：第一个版本号
  private static final int ANY_VERSION_2 = 2; // 静态常量：第二个版本号

  private static final TableMetadata TABLE_METADATA = // 静态常量：表元数据，定义测试表的结构
      ConsensusCommitUtils.buildTransactionTableMetadata( // 使用共识提交工具构建事务表元数据
          TableMetadata.newBuilder() // 创建表元数据构建器
              .addColumn(ANY_NAME_1, DataType.TEXT) // 添加第一列：TEXT类型
              .addColumn(ANY_NAME_2, DataType.TEXT) // 添加第二列：TEXT类型
              .addColumn(ANY_NAME_3, DataType.INT) // 添加第三列：INT类型
              .addColumn(ANY_NAME_4, DataType.TEXT) // 添加第四列：TEXT类型
              .addPartitionKey(ANY_NAME_1) // 设置第一列为分区键
              .addClusteringKey(ANY_NAME_2) // 设置第二列为聚类键
              .build()); // 构建表元数据

  private TransactionResult result; // 成员变量：事务结果对象，用于测试

  @BeforeEach // 在每个测试方法执行前运行
  public void setUp() { // 测试前置方法，初始化测试数据
    // Arrange
    result = // 创建事务结果对象
        new TransactionResult( // 实例化TransactionResult
            new ResultImpl( // 使用ResultImpl包装列数据
                ImmutableMap.<String, Column<?>>builder()
                    .put(ANY_NAME_1, TextColumn.of(ANY_NAME_1, ANY_TEXT_1)) // 添加第一列数据
                    .put(ANY_NAME_2, TextColumn.of(ANY_NAME_2, ANY_TEXT_2)) // 添加第二列数据
                    .put(ANY_NAME_3, IntColumn.of(ANY_NAME_3, ANY_INT_2)) // 添加第三列数据
                    .put(ANY_NAME_4, TextColumn.of(ANY_NAME_4, ANY_TEXT_3)) // 添加第四列数据
                    .put(Attribute.ID, TextColumn.of(Attribute.ID, ANY_ID_2)) // 添加事务ID属性
                    .put(Attribute.PREPARED_AT, BigIntColumn.of(Attribute.PREPARED_AT, ANY_TIME_3)) // 添加准备时间属性
                    .put( // 添加更新前的版本号
                        Attribute.COMMITTED_AT, BigIntColumn.of(Attribute.COMMITTED_AT, ANY_TIME_4)) // 添加提交时间属性
                    .put( // 添加更新前的版本号
                        Attribute.STATE, // 添加事务状态属性
                        IntColumn.of(Attribute.STATE, TransactionState.COMMITTED.get())) // 添加事务状态属性
                    .put(Attribute.VERSION, IntColumn.of(Attribute.VERSION, ANY_VERSION_2)) // 添加版本号属性
                    .put( // 添加更新前的版本号
                        Attribute.BEFORE_PREFIX + ANY_NAME_3, // 添加更新前的第三列值
                        IntColumn.of(Attribute.BEFORE_PREFIX + ANY_NAME_3, ANY_INT_1)) // 添加更新前的第三列值
                    .put( // 添加更新前的版本号
                        Attribute.BEFORE_PREFIX + ANY_NAME_4, // 添加更新前的第四列值
                        TextColumn.of(Attribute.BEFORE_PREFIX + ANY_NAME_4, ANY_TEXT_4)) // 添加更新前的第四列值
                    .put(Attribute.BEFORE_ID, TextColumn.of(Attribute.BEFORE_ID, ANY_ID_1)) // 添加更新前的事务ID
                    .put( // 添加更新前的版本号
                        Attribute.BEFORE_PREPARED_AT, // 添加更新前的准备时间
                        BigIntColumn.of(Attribute.BEFORE_PREPARED_AT, ANY_TIME_1)) // 添加更新前的准备时间
                    .put( // 添加更新前的版本号
                        Attribute.BEFORE_COMMITTED_AT, // 添加更新前的提交时间
                        BigIntColumn.of(Attribute.BEFORE_COMMITTED_AT, ANY_TIME_2)) // 添加更新前的提交时间
                    .put( // 添加更新前的版本号
                        Attribute.BEFORE_STATE, // 添加更新前的事务状态
                        IntColumn.of(Attribute.BEFORE_STATE, TransactionState.COMMITTED.get())) // 添加更新前的事务状态
                    .put( // 添加更新前的版本号
                        Attribute.BEFORE_VERSION, // 添加更新前的版本号
                        IntColumn.of(Attribute.BEFORE_VERSION, ANY_VERSION_1)) // 添加更新前的版本号
                    .build(),
                TABLE_METADATA)); // 传入表元数据
  }

  @Test // 标记为测试方法
  public void getPartitionKey_ResultAndPutGiven_ShouldReturnCorrectKey() { // 测试方法：验证当同时提供Result和Put时，能正确返回分区键
    // Arrange
    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put
            .table("test") // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .intValue(ANY_NAME_3, ANY_INT_3) // 设置第三列的整数值
            .build(); // 构建Put对象

    MergedResult mergedResult = new MergedResult(Optional.of(result), put, TABLE_METADATA); // 创建MergedResult对象，合并result和put

    // Act
    Optional<Key> actual = mergedResult.getPartitionKey(); // 调用getPartitionKey方法获取分区键

    // Assert
    assertThat(actual).isEqualTo(Optional.of(Key.ofText(ANY_NAME_1, ANY_TEXT_1))); // 断言返回的分区键正确
  }

  @Test // 标记为测试方法
  public void getPartitionKey_OnlyPutGiven_ShouldReturnCorrectKey() { // 测试方法：验证当只提供Put时，能正确返回分区键
    // Arrange
    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put
            .table("test") // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .intValue(ANY_NAME_3, ANY_INT_3) // 设置第三列的整数值
            .build(); // 构建Put对象

    MergedResult mergedResult = new MergedResult(Optional.empty(), put, TABLE_METADATA); // 创建MergedResult对象，只使用put

    // Act
    Optional<Key> actual = mergedResult.getPartitionKey(); // 调用getPartitionKey方法获取分区键

    // Assert
    assertThat(actual).isEqualTo(Optional.of(Key.ofText(ANY_NAME_1, ANY_TEXT_1))); // 断言返回的分区键正确
  }

  @Test // 标记为测试方法
  public void getClusteringKey_ResultAndPutGiven_ShouldReturnCorrectKey() { // 测试方法：验证当同时提供Result和Put时，能正确返回聚类键
    // Arrange
    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put
            .table("test") // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .intValue(ANY_NAME_3, ANY_INT_3) // 设置第三列的整数值
            .build(); // 构建Put对象

    MergedResult mergedResult = new MergedResult(Optional.of(result), put, TABLE_METADATA); // 创建MergedResult对象，合并result和put

    // Act
    Optional<Key> actual = mergedResult.getClusteringKey(); // 调用getClusteringKey方法获取聚类键

    // Assert
    assertThat(actual).isEqualTo(Optional.of(Key.ofText(ANY_NAME_2, ANY_TEXT_2))); // 断言返回的聚类键正确
  }

  @Test // 标记为测试方法
  public void getClusteringKey_OnlyPutGiven_ShouldReturnCorrectKey() { // 测试方法：验证当只提供Put时，能正确返回聚类键
    // Arrange
    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put
            .table("test") // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .intValue(ANY_NAME_3, ANY_INT_3) // 设置第三列的整数值
            .build(); // 构建Put对象

    MergedResult mergedResult = new MergedResult(Optional.empty(), put, TABLE_METADATA); // 创建MergedResult对象，只使用put

    // Act
    Optional<Key> actual = mergedResult.getClusteringKey(); // 调用getClusteringKey方法获取聚类键

    // Assert
    assertThat(actual).isEqualTo(Optional.of(Key.ofText(ANY_NAME_2, ANY_TEXT_2))); // 断言返回的聚类键正确
  }

  @Test // 标记为测试方法
  public void getValue_ResultAndPutGiven_ShouldReturnMergedValue() { // 测试方法：验证当同时提供Result和Put时，能正确返回合并后的值
    // Arrange
    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put
            .table("test") // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .intValue(ANY_NAME_3, ANY_INT_3) // 设置第三列的整数值
            .build(); // 构建Put对象

    MergedResult mergedResult = new MergedResult(Optional.of(result), put, TABLE_METADATA); // 创建MergedResult对象，合并result和put

    // Act Assert
    assertThat(mergedResult.getValue(ANY_NAME_1)) // 断言第一列的值
        .isEqualTo(Optional.of(new TextValue(ANY_NAME_1, ANY_TEXT_1))); // 等于预期的文本值
    assertThat(mergedResult.getValue(ANY_NAME_2)) // 断言第二列的值
        .isEqualTo(Optional.of(new TextValue(ANY_NAME_2, ANY_TEXT_2))); // 等于预期的文本值
    assertThat(mergedResult.getValue(ANY_NAME_3)) // 断言第三列的值
        .isEqualTo(Optional.of(new IntValue(ANY_NAME_3, ANY_INT_3))); // 等于预期的整数值（来自Put）
    assertThat(mergedResult.getValue(ANY_NAME_4)) // 断言第四列的值
        .isEqualTo(Optional.of(new TextValue(ANY_NAME_4, ANY_TEXT_3))); // 等于预期的文本值（来自Result）
    assertThat(mergedResult.getValue(Attribute.ID)) // 断言事务ID属性
        .isEqualTo(Optional.of(new TextValue(Attribute.ID, ANY_ID_2))); // 等于预期的事务ID
    assertThat(mergedResult.getValue(Attribute.PREPARED_AT)) // 断言准备时间属性
        .isEqualTo(Optional.of(new BigIntValue(Attribute.PREPARED_AT, ANY_TIME_3))); // 等于预期的准备时间
    assertThat(mergedResult.getValue(Attribute.COMMITTED_AT)) // 断言提交时间属性
        .isEqualTo(Optional.of(new BigIntValue(Attribute.COMMITTED_AT, ANY_TIME_4))); // 等于预期的提交时间
    assertThat(mergedResult.getValue(Attribute.STATE)) // 断言事务状态属性
        .isEqualTo(Optional.of(new IntValue(Attribute.STATE, TransactionState.COMMITTED.get()))); // 等于预期的事务状态
    assertThat(mergedResult.getValue(Attribute.VERSION)) // 断言版本号属性
        .isEqualTo(Optional.of(new IntValue(Attribute.VERSION, ANY_VERSION_2))); // 等于预期的版本号
    assertThat(mergedResult.getValue(Attribute.BEFORE_PREFIX + ANY_NAME_3)) // 断言更新前的第三列值
        .isEqualTo(Optional.of(new IntValue(Attribute.BEFORE_PREFIX + ANY_NAME_3, ANY_INT_1))); // 等于预期的更新前值
    assertThat(mergedResult.getValue(Attribute.BEFORE_ID)) // 断言更新前的事务ID
        .isEqualTo(Optional.of(new TextValue(Attribute.BEFORE_ID, ANY_ID_1))); // 等于预期的更新前事务ID
    assertThat(mergedResult.getValue(Attribute.BEFORE_PREPARED_AT)) // 断言更新前的准备时间
        .isEqualTo(Optional.of(new BigIntValue(Attribute.BEFORE_PREPARED_AT, ANY_TIME_1))); // 等于预期的更新前准备时间
    assertThat(mergedResult.getValue(Attribute.BEFORE_COMMITTED_AT)) // 断言更新前的提交时间
        .isEqualTo(Optional.of(new BigIntValue(Attribute.BEFORE_COMMITTED_AT, ANY_TIME_2))); // 等于预期的更新前提交时间
    assertThat(mergedResult.getValue(Attribute.BEFORE_STATE)) // 断言更新前的事务状态
        .isEqualTo( // 等于预期的列名集合
            Optional.of(new IntValue(Attribute.BEFORE_STATE, TransactionState.COMMITTED.get()))); // 等于预期的更新前事务状态
    assertThat(mergedResult.getValue(Attribute.BEFORE_VERSION)) // 断言更新前的版本号
        .isEqualTo(Optional.of(new IntValue(Attribute.BEFORE_VERSION, ANY_VERSION_1))); // 等于预期的更新前版本号

    assertThat(mergedResult.getContainedColumnNames()) // 断言包含的所有列名
        .isEqualTo( // 等于预期的列名集合
            new HashSet<>( // 创建HashSet
                Arrays.asList( // 将数组转为列表
                    ANY_NAME_1, // 第一列名
                    ANY_NAME_2, // 第二列名
                    ANY_NAME_3, // 第三列名
                    ANY_NAME_4, // 第四列名
                    Attribute.ID, // 事务ID属性
                    Attribute.PREPARED_AT, // 准备时间属性
                    Attribute.COMMITTED_AT, // 提交时间属性
                    Attribute.STATE, // 事务状态属性
                    Attribute.VERSION, // 版本号属性
                    Attribute.BEFORE_PREFIX + ANY_NAME_3, // 更新前的第三列属性
                    Attribute.BEFORE_PREFIX + ANY_NAME_4, // 更新前的第四列属性
                    Attribute.BEFORE_ID, // 更新前的事务ID属性
                    Attribute.BEFORE_PREPARED_AT, // 更新前的准备时间属性
                    Attribute.BEFORE_COMMITTED_AT, // 更新前的提交时间属性
                    Attribute.BEFORE_STATE, // 更新前的事务状态属性
                    Attribute.BEFORE_VERSION))); // 更新前的版本号属性

    assertThat(mergedResult.contains(ANY_NAME_1)).isTrue(); // 断言包含第一列
    assertThat(mergedResult.isNull(ANY_NAME_1)).isFalse(); // 断言第一列不为null
    assertThat(mergedResult.getText(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 断言第一列的文本值正确
    assertThat(mergedResult.getAsObject(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 断言第一列的对象值正确

    assertThat(mergedResult.contains(ANY_NAME_2)).isTrue(); // 断言包含第二列
    assertThat(mergedResult.isNull(ANY_NAME_2)).isFalse(); // 断言第二列不为null
    assertThat(mergedResult.getText(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 断言第二列的文本值正确
    assertThat(mergedResult.getAsObject(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 断言第二列的对象值正确

    assertThat(mergedResult.contains(ANY_NAME_3)).isTrue(); // 断言包含第三列
    assertThat(mergedResult.isNull(ANY_NAME_3)).isFalse(); // 断言第三列不为null
    assertThat(mergedResult.getInt(ANY_NAME_3)).isEqualTo(ANY_INT_3); // 断言第三列的整数值正确
    assertThat(mergedResult.getAsObject(ANY_NAME_3)).isEqualTo(ANY_INT_3); // 断言第三列的对象值正确

    assertThat(mergedResult.contains(ANY_NAME_4)).isTrue(); // 断言包含第四列
    assertThat(mergedResult.isNull(ANY_NAME_4)).isFalse(); // 断言第四列不为null
    assertThat(mergedResult.getText(ANY_NAME_4)).isEqualTo(ANY_TEXT_3); // 断言第四列的文本值正确
    assertThat(mergedResult.getAsObject(ANY_NAME_4)).isEqualTo(ANY_TEXT_3); // 断言第四列的对象值正确

    assertThat(mergedResult.contains(Attribute.ID)).isTrue(); // 断言包含事务ID属性
    assertThat(mergedResult.isNull(Attribute.ID)).isFalse(); // 断言事务ID不为null
    assertThat(mergedResult.getText(Attribute.ID)).isEqualTo(ANY_ID_2); // 断言事务ID的文本值正确
    assertThat(mergedResult.getAsObject(Attribute.ID)).isEqualTo(ANY_ID_2); // 断言事务ID的对象值正确

    assertThat(mergedResult.contains(Attribute.PREPARED_AT)).isTrue(); // 断言包含准备时间属性
    assertThat(mergedResult.isNull(Attribute.PREPARED_AT)).isFalse(); // 断言准备时间不为null
    assertThat(mergedResult.getBigInt(Attribute.PREPARED_AT)).isEqualTo(ANY_TIME_3); // 断言准备时间的大整数正确
    assertThat(mergedResult.getAsObject(Attribute.PREPARED_AT)).isEqualTo(ANY_TIME_3); // 断言准备时间的对象值正确

    assertThat(mergedResult.contains(Attribute.COMMITTED_AT)).isTrue(); // 断言包含提交时间属性
    assertThat(mergedResult.isNull(Attribute.COMMITTED_AT)).isFalse(); // 断言提交时间不为null
    assertThat(mergedResult.getBigInt(Attribute.COMMITTED_AT)).isEqualTo(ANY_TIME_4); // 断言提交时间的大整数正确
    assertThat(mergedResult.getAsObject(Attribute.COMMITTED_AT)).isEqualTo(ANY_TIME_4); // 断言提交时间的对象值正确

    assertThat(mergedResult.contains(Attribute.STATE)).isTrue(); // 断言包含事务状态属性
    assertThat(mergedResult.isNull(Attribute.STATE)).isFalse(); // 断言事务状态不为null
    assertThat(mergedResult.getInt(Attribute.STATE)).isEqualTo(TransactionState.COMMITTED.get()); // 断言事务状态的整数值正确
    assertThat(mergedResult.getAsObject(Attribute.STATE)) // 断言事务状态的对象值
        .isEqualTo(TransactionState.COMMITTED.get()); // 等于预期的事务状态

    assertThat(mergedResult.contains(Attribute.VERSION)).isTrue(); // 断言包含版本号属性
    assertThat(mergedResult.isNull(Attribute.VERSION)).isFalse(); // 断言版本号不为null
    assertThat(mergedResult.getInt(Attribute.VERSION)).isEqualTo(ANY_VERSION_2); // 断言版本号的整数值正确
    assertThat(mergedResult.getAsObject(Attribute.VERSION)).isEqualTo(ANY_VERSION_2); // 断言版本号的对象值正确

    assertThat(mergedResult.contains(Attribute.BEFORE_PREFIX + ANY_NAME_3)).isTrue(); // 断言包含更新前的第三列属性
    assertThat(mergedResult.isNull(Attribute.BEFORE_PREFIX + ANY_NAME_3)).isFalse(); // 断言更新前的第三列不为null
    assertThat(mergedResult.getInt(Attribute.BEFORE_PREFIX + ANY_NAME_3)).isEqualTo(ANY_INT_1); // 断言更新前第三列的整数值正确
    assertThat(mergedResult.getAsObject(Attribute.BEFORE_PREFIX + ANY_NAME_3)).isEqualTo(ANY_INT_1); // 断言更新前第三列的对象值正确

    assertThat(mergedResult.contains(Attribute.BEFORE_PREFIX + ANY_NAME_4)).isTrue(); // 断言包含更新前的第四列属性
    assertThat(mergedResult.isNull(Attribute.BEFORE_PREFIX + ANY_NAME_4)).isFalse(); // 断言更新前的第四列不为null
    assertThat(mergedResult.getText(Attribute.BEFORE_PREFIX + ANY_NAME_4)).isEqualTo(ANY_TEXT_4); // 断言更新前第四列的文本值正确
    assertThat(mergedResult.getAsObject(Attribute.BEFORE_PREFIX + ANY_NAME_4)) // 断言更新前第四列的对象值
        .isEqualTo(ANY_TEXT_4); // 等于预期的文本值

    assertThat(mergedResult.contains(Attribute.BEFORE_ID)).isTrue(); // 断言包含更新前的事务ID属性
    assertThat(mergedResult.isNull(Attribute.BEFORE_ID)).isFalse(); // 断言更新前的事务ID不为null
    assertThat(mergedResult.getText(Attribute.BEFORE_ID)).isEqualTo(ANY_ID_1); // 断言更新前事务ID的文本值正确
    assertThat(mergedResult.getAsObject(Attribute.BEFORE_ID)).isEqualTo(ANY_ID_1); // 断言更新前事务ID的对象值正确

    assertThat(mergedResult.contains(Attribute.BEFORE_PREPARED_AT)).isTrue(); // 断言包含更新前的准备时间属性
    assertThat(mergedResult.isNull(Attribute.BEFORE_PREPARED_AT)).isFalse(); // 断言更新前的准备时间不为null
    assertThat(mergedResult.getBigInt(Attribute.BEFORE_PREPARED_AT)).isEqualTo(ANY_TIME_1); // 断言更新前准备时间的大整数正确
    assertThat(mergedResult.getAsObject(Attribute.BEFORE_PREPARED_AT)).isEqualTo(ANY_TIME_1); // 断言更新前准备时间的对象值正确

    assertThat(mergedResult.contains(Attribute.BEFORE_COMMITTED_AT)).isTrue(); // 断言包含更新前的提交时间属性
    assertThat(mergedResult.isNull(Attribute.BEFORE_COMMITTED_AT)).isFalse(); // 断言更新前的提交时间不为null
    assertThat(mergedResult.getBigInt(Attribute.BEFORE_COMMITTED_AT)).isEqualTo(ANY_TIME_2); // 断言更新前提交时间的大整数正确
    assertThat(mergedResult.getAsObject(Attribute.BEFORE_COMMITTED_AT)).isEqualTo(ANY_TIME_2); // 断言更新前提交时间的对象值正确

    assertThat(mergedResult.contains(Attribute.BEFORE_STATE)).isTrue(); // 断言包含更新前的事务状态属性
    assertThat(mergedResult.isNull(Attribute.BEFORE_STATE)).isFalse(); // 断言更新前的事务状态不为null
    assertThat(mergedResult.getInt(Attribute.BEFORE_STATE)) // 断言更新前事务状态的整数值
        .isEqualTo(TransactionState.COMMITTED.get()); // 等于预期的事务状态
    assertThat(mergedResult.getAsObject(Attribute.BEFORE_STATE)) // 断言更新前事务状态的对象值
        .isEqualTo(TransactionState.COMMITTED.get()); // 等于预期的事务状态

    assertThat(mergedResult.contains(Attribute.BEFORE_VERSION)).isTrue(); // 断言包含更新前的版本号属性
    assertThat(mergedResult.isNull(Attribute.BEFORE_VERSION)).isFalse(); // 断言更新前的版本号不为null
    assertThat(mergedResult.getInt(Attribute.BEFORE_VERSION)).isEqualTo(ANY_VERSION_1); // 断言更新前版本号的整数值正确
    assertThat(mergedResult.getAsObject(Attribute.BEFORE_VERSION)).isEqualTo(ANY_VERSION_1); // 断言更新前版本号的对象值正确
  }

  @Test // 标记为测试方法
  public void getValue_OnlyPutGiven_ShouldReturnMergedValue() {
    // Arrange
    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put
            .table("test") // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .intValue(ANY_NAME_3, ANY_INT_3) // 设置第三列的整数值
            .build(); // 构建Put对象

    MergedResult mergedResult = new MergedResult(Optional.empty(), put, TABLE_METADATA); // 创建MergedResult对象，只使用put

    // Act Assert
    assertThat(mergedResult.getValue(ANY_NAME_1)) // 断言第一列的值
        .isEqualTo(Optional.of(new TextValue(ANY_NAME_1, ANY_TEXT_1))); // 等于预期的文本值
    assertThat(mergedResult.getValue(ANY_NAME_2)) // 断言第二列的值
        .isEqualTo(Optional.of(new TextValue(ANY_NAME_2, ANY_TEXT_2))); // 等于预期的文本值
    assertThat(mergedResult.getValue(ANY_NAME_3)) // 断言第三列的值
        .isEqualTo(Optional.of(new IntValue(ANY_NAME_3, ANY_INT_3))); // 等于预期的整数值（来自Put）
    assertThat(mergedResult.getValue(ANY_NAME_4)) // 断言第四列的值
        .isEqualTo(Optional.of(new TextValue(ANY_NAME_4, (String) null)));
    assertThat(mergedResult.getValue(Attribute.ID)) // 断言事务ID属性
        .isEqualTo(Optional.of(new TextValue(Attribute.ID, (String) null)));
    assertThat(mergedResult.getValue(Attribute.PREPARED_AT)) // 断言准备时间属性
        .isEqualTo(Optional.of(new BigIntValue(Attribute.PREPARED_AT, 0L)));
    assertThat(mergedResult.getValue(Attribute.COMMITTED_AT)) // 断言提交时间属性
        .isEqualTo(Optional.of(new BigIntValue(Attribute.COMMITTED_AT, 0L)));
    assertThat(mergedResult.getValue(Attribute.STATE)) // 断言事务状态属性
        .isEqualTo(Optional.of(new IntValue(Attribute.STATE, 0)));
    assertThat(mergedResult.getValue(Attribute.VERSION)) // 断言版本号属性
        .isEqualTo(Optional.of(new IntValue(Attribute.VERSION, 0)));
    assertThat(mergedResult.getValue(Attribute.BEFORE_PREFIX + ANY_NAME_3)) // 断言更新前的第三列值
        .isEqualTo(Optional.of(new IntValue(Attribute.BEFORE_PREFIX + ANY_NAME_3, 0)));
    assertThat(mergedResult.getValue(Attribute.BEFORE_ID)) // 断言更新前的事务ID
        .isEqualTo(Optional.of(new TextValue(Attribute.BEFORE_ID, (String) null)));
    assertThat(mergedResult.getValue(Attribute.BEFORE_PREPARED_AT)) // 断言更新前的准备时间
        .isEqualTo(Optional.of(new BigIntValue(Attribute.BEFORE_PREPARED_AT, 0L)));
    assertThat(mergedResult.getValue(Attribute.BEFORE_COMMITTED_AT)) // 断言更新前的提交时间
        .isEqualTo(Optional.of(new BigIntValue(Attribute.BEFORE_COMMITTED_AT, 0L)));
    assertThat(mergedResult.getValue(Attribute.BEFORE_STATE)) // 断言更新前的事务状态
        .isEqualTo(Optional.of(new IntValue(Attribute.BEFORE_STATE, 0)));
    assertThat(mergedResult.getValue(Attribute.BEFORE_VERSION)) // 断言更新前的版本号
        .isEqualTo(Optional.of(new IntValue(Attribute.BEFORE_VERSION, 0)));

    assertThat(mergedResult.getContainedColumnNames()) // 断言包含的所有列名
        .isEqualTo( // 等于预期的列名集合
            new HashSet<>( // 创建HashSet
                Arrays.asList( // 将数组转为列表
                    ANY_NAME_1, // 第一列名
                    ANY_NAME_2, // 第二列名
                    ANY_NAME_3, // 第三列名
                    ANY_NAME_4, // 第四列名
                    Attribute.ID, // 事务ID属性
                    Attribute.PREPARED_AT, // 准备时间属性
                    Attribute.COMMITTED_AT, // 提交时间属性
                    Attribute.STATE, // 事务状态属性
                    Attribute.VERSION, // 版本号属性
                    Attribute.BEFORE_PREFIX + ANY_NAME_3, // 更新前的第三列属性
                    Attribute.BEFORE_PREFIX + ANY_NAME_4, // 更新前的第四列属性
                    Attribute.BEFORE_ID, // 更新前的事务ID属性
                    Attribute.BEFORE_PREPARED_AT, // 更新前的准备时间属性
                    Attribute.BEFORE_COMMITTED_AT, // 更新前的提交时间属性
                    Attribute.BEFORE_STATE, // 更新前的事务状态属性
                    Attribute.BEFORE_VERSION))); // 更新前的版本号属性

    assertThat(mergedResult.contains(ANY_NAME_1)).isTrue(); // 断言包含第一列
    assertThat(mergedResult.isNull(ANY_NAME_1)).isFalse(); // 断言第一列不为null
    assertThat(mergedResult.getText(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 断言第一列的文本值正确
    assertThat(mergedResult.getAsObject(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 断言第一列的对象值正确

    assertThat(mergedResult.contains(ANY_NAME_2)).isTrue(); // 断言包含第二列
    assertThat(mergedResult.isNull(ANY_NAME_2)).isFalse(); // 断言第二列不为null
    assertThat(mergedResult.getText(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 断言第二列的文本值正确
    assertThat(mergedResult.getAsObject(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 断言第二列的对象值正确

    assertThat(mergedResult.contains(ANY_NAME_3)).isTrue(); // 断言包含第三列
    assertThat(mergedResult.isNull(ANY_NAME_3)).isFalse(); // 断言第三列不为null
    assertThat(mergedResult.getInt(ANY_NAME_3)).isEqualTo(ANY_INT_3); // 断言第三列的整数值正确
    assertThat(mergedResult.getAsObject(ANY_NAME_3)).isEqualTo(ANY_INT_3); // 断言第三列的对象值正确

    assertThat(mergedResult.contains(ANY_NAME_4)).isTrue(); // 断言包含第四列
    assertThat(mergedResult.isNull(ANY_NAME_4)).isTrue();
    assertThat(mergedResult.getText(ANY_NAME_4)).isNull();
    assertThat(mergedResult.getAsObject(ANY_NAME_4)).isNull();

    assertThat(mergedResult.contains(Attribute.ID)).isTrue(); // 断言包含事务ID属性
    assertThat(mergedResult.isNull(Attribute.ID)).isTrue();
    assertThat(mergedResult.getText(Attribute.ID)).isNull();
    assertThat(mergedResult.getAsObject(Attribute.ID)).isNull();

    assertThat(mergedResult.contains(Attribute.PREPARED_AT)).isTrue(); // 断言包含准备时间属性
    assertThat(mergedResult.isNull(Attribute.PREPARED_AT)).isTrue();
    assertThat(mergedResult.getBigInt(Attribute.PREPARED_AT)).isEqualTo(0L);
    assertThat(mergedResult.getAsObject(Attribute.PREPARED_AT)).isNull();

    assertThat(mergedResult.contains(Attribute.COMMITTED_AT)).isTrue(); // 断言包含提交时间属性
    assertThat(mergedResult.isNull(Attribute.COMMITTED_AT)).isTrue();
    assertThat(mergedResult.getBigInt(Attribute.COMMITTED_AT)).isEqualTo(0L);
    assertThat(mergedResult.getAsObject(Attribute.COMMITTED_AT)).isNull();

    assertThat(mergedResult.contains(Attribute.STATE)).isTrue(); // 断言包含事务状态属性
    assertThat(mergedResult.isNull(Attribute.STATE)).isTrue();
    assertThat(mergedResult.getInt(Attribute.STATE)).isEqualTo(0);
    assertThat(mergedResult.getAsObject(Attribute.STATE)).isNull();

    assertThat(mergedResult.contains(Attribute.VERSION)).isTrue(); // 断言包含版本号属性
    assertThat(mergedResult.isNull(Attribute.VERSION)).isTrue();
    assertThat(mergedResult.getInt(Attribute.VERSION)).isEqualTo(0);
    assertThat(mergedResult.getAsObject(Attribute.VERSION)).isNull();

    assertThat(mergedResult.contains(Attribute.BEFORE_PREFIX + ANY_NAME_3)).isTrue(); // 断言包含更新前的第三列属性
    assertThat(mergedResult.isNull(Attribute.BEFORE_PREFIX + ANY_NAME_3)).isTrue();
    assertThat(mergedResult.getInt(Attribute.BEFORE_PREFIX + ANY_NAME_3)).isEqualTo(0);
    assertThat(mergedResult.getAsObject(Attribute.BEFORE_PREFIX + ANY_NAME_3)).isNull();

    assertThat(mergedResult.contains(Attribute.BEFORE_PREFIX + ANY_NAME_4)).isTrue(); // 断言包含更新前的第四列属性
    assertThat(mergedResult.isNull(Attribute.BEFORE_PREFIX + ANY_NAME_4)).isTrue();
    assertThat(mergedResult.getText(Attribute.BEFORE_PREFIX + ANY_NAME_4)).isNull();
    assertThat(mergedResult.getAsObject(Attribute.BEFORE_PREFIX + ANY_NAME_4)).isNull();

    assertThat(mergedResult.contains(Attribute.BEFORE_ID)).isTrue(); // 断言包含更新前的事务ID属性
    assertThat(mergedResult.isNull(Attribute.BEFORE_ID)).isTrue();
    assertThat(mergedResult.getText(Attribute.BEFORE_ID)).isNull();
    assertThat(mergedResult.getAsObject(Attribute.BEFORE_ID)).isNull();

    assertThat(mergedResult.contains(Attribute.BEFORE_PREPARED_AT)).isTrue(); // 断言包含更新前的准备时间属性
    assertThat(mergedResult.isNull(Attribute.BEFORE_PREPARED_AT)).isTrue();
    assertThat(mergedResult.getBigInt(Attribute.BEFORE_PREPARED_AT)).isEqualTo(0L);
    assertThat(mergedResult.getAsObject(Attribute.BEFORE_PREPARED_AT)).isNull();

    assertThat(mergedResult.contains(Attribute.BEFORE_COMMITTED_AT)).isTrue(); // 断言包含更新前的提交时间属性
    assertThat(mergedResult.isNull(Attribute.BEFORE_COMMITTED_AT)).isTrue();
    assertThat(mergedResult.getBigInt(Attribute.BEFORE_COMMITTED_AT)).isEqualTo(0L);
    assertThat(mergedResult.getAsObject(Attribute.BEFORE_COMMITTED_AT)).isNull();

    assertThat(mergedResult.contains(Attribute.BEFORE_STATE)).isTrue(); // 断言包含更新前的事务状态属性
    assertThat(mergedResult.isNull(Attribute.BEFORE_STATE)).isTrue();
    assertThat(mergedResult.getInt(Attribute.BEFORE_STATE)).isEqualTo(0);
    assertThat(mergedResult.getAsObject(Attribute.BEFORE_STATE)).isNull();

    assertThat(mergedResult.contains(Attribute.BEFORE_VERSION)).isTrue(); // 断言包含更新前的版本号属性
    assertThat(mergedResult.isNull(Attribute.BEFORE_VERSION)).isTrue();
    assertThat(mergedResult.getInt(Attribute.BEFORE_VERSION)).isEqualTo(0);
    assertThat(mergedResult.getAsObject(Attribute.BEFORE_VERSION)).isNull();
  }

  @Test // 标记为测试方法
  public void getValue_ResultAndPutWithNullValueGiven_ShouldReturnMergedValue() {
    // Arrange
    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put
            .table("test") // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .intValue(ANY_NAME_3, ANY_INT_3) // 设置第三列的整数值
            .textValue(ANY_NAME_4, null)
            .build(); // 构建Put对象

    MergedResult mergedResult = new MergedResult(Optional.of(result), put, TABLE_METADATA); // 创建MergedResult对象，合并result和put

    // Act Assert
    assertThat(mergedResult.getValue(ANY_NAME_1)) // 断言第一列的值
        .isEqualTo(Optional.of(new TextValue(ANY_NAME_1, ANY_TEXT_1))); // 等于预期的文本值
    assertThat(mergedResult.getValue(ANY_NAME_2)) // 断言第二列的值
        .isEqualTo(Optional.of(new TextValue(ANY_NAME_2, ANY_TEXT_2))); // 等于预期的文本值
    assertThat(mergedResult.getValue(ANY_NAME_3)) // 断言第三列的值
        .isEqualTo(Optional.of(new IntValue(ANY_NAME_3, ANY_INT_3))); // 等于预期的整数值（来自Put）
    assertThat(mergedResult.getValue(ANY_NAME_4)) // 断言第四列的值
        .isEqualTo(Optional.of(new TextValue(ANY_NAME_4, (String) null)));
    assertThat(mergedResult.getValue(Attribute.ID)) // 断言事务ID属性
        .isEqualTo(Optional.of(new TextValue(Attribute.ID, ANY_ID_2))); // 等于预期的事务ID
    assertThat(mergedResult.getValue(Attribute.PREPARED_AT)) // 断言准备时间属性
        .isEqualTo(Optional.of(new BigIntValue(Attribute.PREPARED_AT, ANY_TIME_3))); // 等于预期的准备时间
    assertThat(mergedResult.getValue(Attribute.COMMITTED_AT)) // 断言提交时间属性
        .isEqualTo(Optional.of(new BigIntValue(Attribute.COMMITTED_AT, ANY_TIME_4))); // 等于预期的提交时间
    assertThat(mergedResult.getValue(Attribute.STATE)) // 断言事务状态属性
        .isEqualTo(Optional.of(new IntValue(Attribute.STATE, TransactionState.COMMITTED.get()))); // 等于预期的事务状态
    assertThat(mergedResult.getValue(Attribute.VERSION)) // 断言版本号属性
        .isEqualTo(Optional.of(new IntValue(Attribute.VERSION, ANY_VERSION_2))); // 等于预期的版本号
    assertThat(mergedResult.getValue(Attribute.BEFORE_PREFIX + ANY_NAME_3)) // 断言更新前的第三列值
        .isEqualTo(Optional.of(new IntValue(Attribute.BEFORE_PREFIX + ANY_NAME_3, ANY_INT_1))); // 等于预期的更新前值
    assertThat(mergedResult.getValue(Attribute.BEFORE_ID)) // 断言更新前的事务ID
        .isEqualTo(Optional.of(new TextValue(Attribute.BEFORE_ID, ANY_ID_1))); // 等于预期的更新前事务ID
    assertThat(mergedResult.getValue(Attribute.BEFORE_PREPARED_AT)) // 断言更新前的准备时间
        .isEqualTo(Optional.of(new BigIntValue(Attribute.BEFORE_PREPARED_AT, ANY_TIME_1))); // 等于预期的更新前准备时间
    assertThat(mergedResult.getValue(Attribute.BEFORE_COMMITTED_AT)) // 断言更新前的提交时间
        .isEqualTo(Optional.of(new BigIntValue(Attribute.BEFORE_COMMITTED_AT, ANY_TIME_2))); // 等于预期的更新前提交时间
    assertThat(mergedResult.getValue(Attribute.BEFORE_STATE)) // 断言更新前的事务状态
        .isEqualTo( // 等于预期的列名集合
            Optional.of(new IntValue(Attribute.BEFORE_STATE, TransactionState.COMMITTED.get()))); // 等于预期的更新前事务状态
    assertThat(mergedResult.getValue(Attribute.BEFORE_VERSION)) // 断言更新前的版本号
        .isEqualTo(Optional.of(new IntValue(Attribute.BEFORE_VERSION, ANY_VERSION_1))); // 等于预期的更新前版本号

    assertThat(mergedResult.getContainedColumnNames()) // 断言包含的所有列名
        .isEqualTo( // 等于预期的列名集合
            new HashSet<>( // 创建HashSet
                Arrays.asList( // 将数组转为列表
                    ANY_NAME_1, // 第一列名
                    ANY_NAME_2, // 第二列名
                    ANY_NAME_3, // 第三列名
                    ANY_NAME_4, // 第四列名
                    Attribute.ID, // 事务ID属性
                    Attribute.PREPARED_AT, // 准备时间属性
                    Attribute.COMMITTED_AT, // 提交时间属性
                    Attribute.STATE, // 事务状态属性
                    Attribute.VERSION, // 版本号属性
                    Attribute.BEFORE_PREFIX + ANY_NAME_3, // 更新前的第三列属性
                    Attribute.BEFORE_PREFIX + ANY_NAME_4, // 更新前的第四列属性
                    Attribute.BEFORE_ID, // 更新前的事务ID属性
                    Attribute.BEFORE_PREPARED_AT, // 更新前的准备时间属性
                    Attribute.BEFORE_COMMITTED_AT, // 更新前的提交时间属性
                    Attribute.BEFORE_STATE, // 更新前的事务状态属性
                    Attribute.BEFORE_VERSION))); // 更新前的版本号属性

    assertThat(mergedResult.contains(ANY_NAME_1)).isTrue(); // 断言包含第一列
    assertThat(mergedResult.isNull(ANY_NAME_1)).isFalse(); // 断言第一列不为null
    assertThat(mergedResult.getText(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 断言第一列的文本值正确
    assertThat(mergedResult.getAsObject(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 断言第一列的对象值正确

    assertThat(mergedResult.contains(ANY_NAME_2)).isTrue(); // 断言包含第二列
    assertThat(mergedResult.isNull(ANY_NAME_2)).isFalse(); // 断言第二列不为null
    assertThat(mergedResult.getText(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 断言第二列的文本值正确
    assertThat(mergedResult.getAsObject(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 断言第二列的对象值正确

    assertThat(mergedResult.contains(ANY_NAME_3)).isTrue(); // 断言包含第三列
    assertThat(mergedResult.isNull(ANY_NAME_3)).isFalse(); // 断言第三列不为null
    assertThat(mergedResult.getInt(ANY_NAME_3)).isEqualTo(ANY_INT_3); // 断言第三列的整数值正确
    assertThat(mergedResult.getAsObject(ANY_NAME_3)).isEqualTo(ANY_INT_3); // 断言第三列的对象值正确

    assertThat(mergedResult.contains(ANY_NAME_4)).isTrue(); // 断言包含第四列
    assertThat(mergedResult.isNull(ANY_NAME_4)).isTrue();
    assertThat(mergedResult.getText(ANY_NAME_4)).isNull();
    assertThat(mergedResult.getAsObject(ANY_NAME_4)).isNull();

    assertThat(mergedResult.contains(Attribute.ID)).isTrue(); // 断言包含事务ID属性
    assertThat(mergedResult.isNull(Attribute.ID)).isFalse(); // 断言事务ID不为null
    assertThat(mergedResult.getText(Attribute.ID)).isEqualTo(ANY_ID_2); // 断言事务ID的文本值正确
    assertThat(mergedResult.getAsObject(Attribute.ID)).isEqualTo(ANY_ID_2); // 断言事务ID的对象值正确

    assertThat(mergedResult.contains(Attribute.PREPARED_AT)).isTrue(); // 断言包含准备时间属性
    assertThat(mergedResult.isNull(Attribute.PREPARED_AT)).isFalse(); // 断言准备时间不为null
    assertThat(mergedResult.getBigInt(Attribute.PREPARED_AT)).isEqualTo(ANY_TIME_3); // 断言准备时间的大整数正确
    assertThat(mergedResult.getAsObject(Attribute.PREPARED_AT)).isEqualTo(ANY_TIME_3); // 断言准备时间的对象值正确

    assertThat(mergedResult.contains(Attribute.COMMITTED_AT)).isTrue(); // 断言包含提交时间属性
    assertThat(mergedResult.isNull(Attribute.COMMITTED_AT)).isFalse(); // 断言提交时间不为null
    assertThat(mergedResult.getBigInt(Attribute.COMMITTED_AT)).isEqualTo(ANY_TIME_4); // 断言提交时间的大整数正确
    assertThat(mergedResult.getAsObject(Attribute.COMMITTED_AT)).isEqualTo(ANY_TIME_4); // 断言提交时间的对象值正确

    assertThat(mergedResult.contains(Attribute.STATE)).isTrue(); // 断言包含事务状态属性
    assertThat(mergedResult.isNull(Attribute.STATE)).isFalse(); // 断言事务状态不为null
    assertThat(mergedResult.getInt(Attribute.STATE)).isEqualTo(TransactionState.COMMITTED.get()); // 断言事务状态的整数值正确
    assertThat(mergedResult.getAsObject(Attribute.STATE)) // 断言事务状态的对象值
        .isEqualTo(TransactionState.COMMITTED.get()); // 等于预期的事务状态

    assertThat(mergedResult.contains(Attribute.VERSION)).isTrue(); // 断言包含版本号属性
    assertThat(mergedResult.isNull(Attribute.VERSION)).isFalse(); // 断言版本号不为null
    assertThat(mergedResult.getInt(Attribute.VERSION)).isEqualTo(ANY_VERSION_2); // 断言版本号的整数值正确
    assertThat(mergedResult.getAsObject(Attribute.VERSION)).isEqualTo(ANY_VERSION_2); // 断言版本号的对象值正确

    assertThat(mergedResult.contains(Attribute.BEFORE_PREFIX + ANY_NAME_3)).isTrue(); // 断言包含更新前的第三列属性
    assertThat(mergedResult.isNull(Attribute.BEFORE_PREFIX + ANY_NAME_3)).isFalse(); // 断言更新前的第三列不为null
    assertThat(mergedResult.getInt(Attribute.BEFORE_PREFIX + ANY_NAME_3)).isEqualTo(ANY_INT_1); // 断言更新前第三列的整数值正确
    assertThat(mergedResult.getAsObject(Attribute.BEFORE_PREFIX + ANY_NAME_3)).isEqualTo(ANY_INT_1); // 断言更新前第三列的对象值正确

    assertThat(mergedResult.contains(Attribute.BEFORE_PREFIX + ANY_NAME_4)).isTrue(); // 断言包含更新前的第四列属性
    assertThat(mergedResult.isNull(Attribute.BEFORE_PREFIX + ANY_NAME_4)).isFalse(); // 断言更新前的第四列不为null
    assertThat(mergedResult.getText(Attribute.BEFORE_PREFIX + ANY_NAME_4)).isEqualTo(ANY_TEXT_4); // 断言更新前第四列的文本值正确
    assertThat(mergedResult.getAsObject(Attribute.BEFORE_PREFIX + ANY_NAME_4)) // 断言更新前第四列的对象值
        .isEqualTo(ANY_TEXT_4); // 等于预期的文本值

    assertThat(mergedResult.contains(Attribute.BEFORE_ID)).isTrue(); // 断言包含更新前的事务ID属性
    assertThat(mergedResult.isNull(Attribute.BEFORE_ID)).isFalse(); // 断言更新前的事务ID不为null
    assertThat(mergedResult.getText(Attribute.BEFORE_ID)).isEqualTo(ANY_ID_1); // 断言更新前事务ID的文本值正确
    assertThat(mergedResult.getAsObject(Attribute.BEFORE_ID)).isEqualTo(ANY_ID_1); // 断言更新前事务ID的对象值正确

    assertThat(mergedResult.contains(Attribute.BEFORE_PREPARED_AT)).isTrue(); // 断言包含更新前的准备时间属性
    assertThat(mergedResult.isNull(Attribute.BEFORE_PREPARED_AT)).isFalse(); // 断言更新前的准备时间不为null
    assertThat(mergedResult.getBigInt(Attribute.BEFORE_PREPARED_AT)).isEqualTo(ANY_TIME_1); // 断言更新前准备时间的大整数正确
    assertThat(mergedResult.getAsObject(Attribute.BEFORE_PREPARED_AT)).isEqualTo(ANY_TIME_1); // 断言更新前准备时间的对象值正确

    assertThat(mergedResult.contains(Attribute.BEFORE_COMMITTED_AT)).isTrue(); // 断言包含更新前的提交时间属性
    assertThat(mergedResult.isNull(Attribute.BEFORE_COMMITTED_AT)).isFalse(); // 断言更新前的提交时间不为null
    assertThat(mergedResult.getBigInt(Attribute.BEFORE_COMMITTED_AT)).isEqualTo(ANY_TIME_2); // 断言更新前提交时间的大整数正确
    assertThat(mergedResult.getAsObject(Attribute.BEFORE_COMMITTED_AT)).isEqualTo(ANY_TIME_2); // 断言更新前提交时间的对象值正确

    assertThat(mergedResult.contains(Attribute.BEFORE_STATE)).isTrue(); // 断言包含更新前的事务状态属性
    assertThat(mergedResult.isNull(Attribute.BEFORE_STATE)).isFalse(); // 断言更新前的事务状态不为null
    assertThat(mergedResult.getInt(Attribute.BEFORE_STATE)) // 断言更新前事务状态的整数值
        .isEqualTo(TransactionState.COMMITTED.get()); // 等于预期的事务状态
    assertThat(mergedResult.getAsObject(Attribute.BEFORE_STATE)) // 断言更新前事务状态的对象值
        .isEqualTo(TransactionState.COMMITTED.get()); // 等于预期的事务状态

    assertThat(mergedResult.contains(Attribute.BEFORE_VERSION)).isTrue(); // 断言包含更新前的版本号属性
    assertThat(mergedResult.isNull(Attribute.BEFORE_VERSION)).isFalse(); // 断言更新前的版本号不为null
    assertThat(mergedResult.getInt(Attribute.BEFORE_VERSION)).isEqualTo(ANY_VERSION_1); // 断言更新前版本号的整数值正确
    assertThat(mergedResult.getAsObject(Attribute.BEFORE_VERSION)).isEqualTo(ANY_VERSION_1); // 断言更新前版本号的对象值正确
  }

  @Test // 标记为测试方法
  public void getValues_ResultAndPutGiven_ShouldReturnMergedValues() {
    // Arrange
    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put
            .table("test") // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .intValue(ANY_NAME_3, ANY_INT_3) // 设置第三列的整数值
            .build(); // 构建Put对象

    MergedResult mergedResult = new MergedResult(Optional.of(result), put, TABLE_METADATA); // 创建MergedResult对象，合并result和put

    // Act
    Map<String, Value<?>> values = mergedResult.getValues();

    // Assert
    assertThat(values.get(ANY_NAME_1)).isEqualTo(new TextValue(ANY_NAME_1, ANY_TEXT_1));
    assertThat(values.get(ANY_NAME_2)).isEqualTo(new TextValue(ANY_NAME_2, ANY_TEXT_2));
    assertThat(values.get(ANY_NAME_3)).isEqualTo(new IntValue(ANY_NAME_3, ANY_INT_3));
    assertThat(values.get(ANY_NAME_4)).isEqualTo(new TextValue(ANY_NAME_4, ANY_TEXT_3));
    assertThat(values.get(Attribute.ID)).isEqualTo(new TextValue(Attribute.ID, ANY_ID_2));
    assertThat(values.get(Attribute.PREPARED_AT))
        .isEqualTo(new BigIntValue(Attribute.PREPARED_AT, ANY_TIME_3));
    assertThat(values.get(Attribute.COMMITTED_AT))
        .isEqualTo(new BigIntValue(Attribute.COMMITTED_AT, ANY_TIME_4));
    assertThat(values.get(Attribute.STATE))
        .isEqualTo(new IntValue(Attribute.STATE, TransactionState.COMMITTED.get()));
    assertThat(values.get(Attribute.VERSION))
        .isEqualTo(new IntValue(Attribute.VERSION, ANY_VERSION_2));
    assertThat(values.get(Attribute.BEFORE_PREFIX + ANY_NAME_3))
        .isEqualTo(new IntValue(Attribute.BEFORE_PREFIX + ANY_NAME_3, ANY_INT_1));
    assertThat(values.get(Attribute.BEFORE_ID))
        .isEqualTo(new TextValue(Attribute.BEFORE_ID, ANY_ID_1));
    assertThat(values.get(Attribute.BEFORE_PREPARED_AT))
        .isEqualTo(new BigIntValue(Attribute.BEFORE_PREPARED_AT, ANY_TIME_1));
    assertThat(values.get(Attribute.BEFORE_COMMITTED_AT))
        .isEqualTo(new BigIntValue(Attribute.BEFORE_COMMITTED_AT, ANY_TIME_2));
    assertThat(values.get(Attribute.BEFORE_STATE))
        .isEqualTo(new IntValue(Attribute.BEFORE_STATE, TransactionState.COMMITTED.get()));
    assertThat(values.get(Attribute.BEFORE_VERSION))
        .isEqualTo(new IntValue(Attribute.BEFORE_VERSION, ANY_VERSION_1));
  }

  @Test // 标记为测试方法
  public void getValues_OnlyPutGiven_ShouldReturnMergedValues() {
    // Arrange
    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put
            .table("test") // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .intValue(ANY_NAME_3, ANY_INT_3) // 设置第三列的整数值
            .build(); // 构建Put对象

    MergedResult mergedResult = new MergedResult(Optional.empty(), put, TABLE_METADATA); // 创建MergedResult对象，只使用put

    // Act
    Map<String, Value<?>> values = mergedResult.getValues();

    // Assert
    assertThat(values.get(ANY_NAME_1)).isEqualTo(new TextValue(ANY_NAME_1, ANY_TEXT_1));
    assertThat(values.get(ANY_NAME_2)).isEqualTo(new TextValue(ANY_NAME_2, ANY_TEXT_2));
    assertThat(values.get(ANY_NAME_3)).isEqualTo(new IntValue(ANY_NAME_3, ANY_INT_3));
    assertThat(values.get(ANY_NAME_4)).isEqualTo(new TextValue(ANY_NAME_4, (String) null));
    assertThat(values.get(Attribute.ID)).isEqualTo(new TextValue(Attribute.ID, (String) null));
    assertThat(values.get(Attribute.PREPARED_AT))
        .isEqualTo(new BigIntValue(Attribute.PREPARED_AT, 0L));
    assertThat(values.get(Attribute.COMMITTED_AT))
        .isEqualTo(new BigIntValue(Attribute.COMMITTED_AT, 0L));
    assertThat(values.get(Attribute.STATE)).isEqualTo(new IntValue(Attribute.STATE, 0));
    assertThat(values.get(Attribute.VERSION)).isEqualTo(new IntValue(Attribute.VERSION, 0));
    assertThat(values.get(Attribute.BEFORE_PREFIX + ANY_NAME_3))
        .isEqualTo(new IntValue(Attribute.BEFORE_PREFIX + ANY_NAME_3, 0));
    assertThat(values.get(Attribute.BEFORE_ID))
        .isEqualTo(new TextValue(Attribute.BEFORE_ID, (String) null));
    assertThat(values.get(Attribute.BEFORE_PREPARED_AT))
        .isEqualTo(new BigIntValue(Attribute.BEFORE_PREPARED_AT, 0L));
    assertThat(values.get(Attribute.BEFORE_COMMITTED_AT))
        .isEqualTo(new BigIntValue(Attribute.BEFORE_COMMITTED_AT, 0L));
    assertThat(values.get(Attribute.BEFORE_STATE))
        .isEqualTo(new IntValue(Attribute.BEFORE_STATE, 0));
    assertThat(values.get(Attribute.BEFORE_VERSION))
        .isEqualTo(new IntValue(Attribute.BEFORE_VERSION, 0));
  }

  @Test // 标记为测试方法
  public void getValues_ResultAndPutWithNullValueGiven_ShouldReturnMergedValues() {
    // Arrange
    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put
            .table("test") // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .intValue(ANY_NAME_3, ANY_INT_3) // 设置第三列的整数值
            .textValue(ANY_NAME_4, null)
            .build(); // 构建Put对象

    MergedResult mergedResult = new MergedResult(Optional.of(result), put, TABLE_METADATA); // 创建MergedResult对象，合并result和put

    // Act
    Map<String, Value<?>> values = mergedResult.getValues();

    // Assert
    assertThat(values.get(ANY_NAME_1)).isEqualTo(new TextValue(ANY_NAME_1, ANY_TEXT_1));
    assertThat(values.get(ANY_NAME_2)).isEqualTo(new TextValue(ANY_NAME_2, ANY_TEXT_2));
    assertThat(values.get(ANY_NAME_3)).isEqualTo(new IntValue(ANY_NAME_3, ANY_INT_3));
    assertThat(values.get(ANY_NAME_4)).isEqualTo(new TextValue(ANY_NAME_4, (String) null));
    assertThat(values.get(Attribute.ID)).isEqualTo(new TextValue(Attribute.ID, ANY_ID_2));
    assertThat(values.get(Attribute.PREPARED_AT))
        .isEqualTo(new BigIntValue(Attribute.PREPARED_AT, ANY_TIME_3));
    assertThat(values.get(Attribute.COMMITTED_AT))
        .isEqualTo(new BigIntValue(Attribute.COMMITTED_AT, ANY_TIME_4));
    assertThat(values.get(Attribute.STATE))
        .isEqualTo(new IntValue(Attribute.STATE, TransactionState.COMMITTED.get()));
    assertThat(values.get(Attribute.VERSION))
        .isEqualTo(new IntValue(Attribute.VERSION, ANY_VERSION_2));
    assertThat(values.get(Attribute.BEFORE_PREFIX + ANY_NAME_3))
        .isEqualTo(new IntValue(Attribute.BEFORE_PREFIX + ANY_NAME_3, ANY_INT_1));
    assertThat(values.get(Attribute.BEFORE_ID))
        .isEqualTo(new TextValue(Attribute.BEFORE_ID, ANY_ID_1));
    assertThat(values.get(Attribute.BEFORE_PREPARED_AT))
        .isEqualTo(new BigIntValue(Attribute.BEFORE_PREPARED_AT, ANY_TIME_1));
    assertThat(values.get(Attribute.BEFORE_COMMITTED_AT))
        .isEqualTo(new BigIntValue(Attribute.BEFORE_COMMITTED_AT, ANY_TIME_2));
    assertThat(values.get(Attribute.BEFORE_STATE))
        .isEqualTo(new IntValue(Attribute.BEFORE_STATE, TransactionState.COMMITTED.get()));
    assertThat(values.get(Attribute.BEFORE_VERSION))
        .isEqualTo(new IntValue(Attribute.BEFORE_VERSION, ANY_VERSION_1));
  }

  @Test // 标记为测试方法
  public void equals_SamePutAndResultGiven_ShouldReturnTrue() {
    // Arrange
    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put
            .table("test") // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .intValue(ANY_NAME_3, ANY_INT_3) // 设置第三列的整数值
            .build(); // 构建Put对象

    MergedResult mergedResult = new MergedResult(Optional.of(result), put, TABLE_METADATA); // 创建MergedResult对象，合并result和put
    MergedResult anotherMergedResult = new MergedResult(Optional.of(result), put, TABLE_METADATA);

    // Act
    boolean isEqual = mergedResult.equals(anotherMergedResult);

    // Assert
    assertThat(isEqual).isTrue();
  }

  @Test // 标记为测试方法
  public void equals_DifferentPutAndResultGiven_ShouldReturnFalse() {
    // Arrange
    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put
            .table("test") // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .intValue(ANY_NAME_3, ANY_INT_3) // 设置第三列的整数值
            .build(); // 构建Put对象

    MergedResult mergedResult = new MergedResult(Optional.of(result), put, TABLE_METADATA); // 创建MergedResult对象，合并result和put
    MergedResult anotherMergedResult = new MergedResult(Optional.empty(), put, TABLE_METADATA);

    // Act
    boolean isEqual = mergedResult.equals(anotherMergedResult);

    // Assert
    assertThat(isEqual).isFalse();
  }

  @Test // 标记为测试方法
  public void equals_ResultImplWithSamePutAndResultGiven_ShouldReturnTrue() {
    // Arrange
    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put
            .table("test") // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .intValue(ANY_NAME_3, ANY_INT_3) // 设置第三列的整数值
            .build(); // 构建Put对象

    MergedResult mergedResult = new MergedResult(Optional.of(result), put, TABLE_METADATA); // 创建MergedResult对象，合并result和put
    Result another =
        new ResultImpl(
            ImmutableMap.<String, Column<?>>builder()
                .put(ANY_NAME_1, TextColumn.of(ANY_NAME_1, ANY_TEXT_1))
                .put(ANY_NAME_2, TextColumn.of(ANY_NAME_2, ANY_TEXT_2))
                .put(ANY_NAME_3, IntColumn.of(ANY_NAME_3, ANY_INT_3))
                .put(ANY_NAME_4, TextColumn.of(ANY_NAME_4, ANY_TEXT_3))
                .put(Attribute.ID, TextColumn.of(Attribute.ID, ANY_ID_2))
                .put(Attribute.PREPARED_AT, BigIntColumn.of(Attribute.PREPARED_AT, ANY_TIME_3))
                .put(Attribute.COMMITTED_AT, BigIntColumn.of(Attribute.COMMITTED_AT, ANY_TIME_4))
                .put(
                    Attribute.STATE, // 事务状态属性
                    IntColumn.of(Attribute.STATE, TransactionState.COMMITTED.get()))
                .put(Attribute.VERSION, IntColumn.of(Attribute.VERSION, ANY_VERSION_2))
                .put(
                    Attribute.BEFORE_PREFIX + ANY_NAME_3, // 更新前的第三列属性
                    IntColumn.of(Attribute.BEFORE_PREFIX + ANY_NAME_3, ANY_INT_1))
                .put(
                    Attribute.BEFORE_PREFIX + ANY_NAME_4, // 更新前的第四列属性
                    TextColumn.of(Attribute.BEFORE_PREFIX + ANY_NAME_4, ANY_TEXT_4))
                .put(Attribute.BEFORE_ID, TextColumn.of(Attribute.BEFORE_ID, ANY_ID_1))
                .put(
                    Attribute.BEFORE_PREPARED_AT, // 更新前的准备时间属性
                    BigIntColumn.of(Attribute.BEFORE_PREPARED_AT, ANY_TIME_1))
                .put(
                    Attribute.BEFORE_COMMITTED_AT, // 更新前的提交时间属性
                    BigIntColumn.of(Attribute.BEFORE_COMMITTED_AT, ANY_TIME_2))
                .put(
                    Attribute.BEFORE_STATE, // 更新前的事务状态属性
                    IntColumn.of(Attribute.BEFORE_STATE, TransactionState.COMMITTED.get()))
                .put(
                    Attribute.BEFORE_VERSION, IntColumn.of(Attribute.BEFORE_VERSION, ANY_VERSION_1))
                .build(),
            TABLE_METADATA);

    // Act Assert
    assertThat(mergedResult.equals(another)).isTrue();
  }

  @Test // 标记为测试方法
  public void equals_ResultImplWithDifferentPutAndResultGiven_ShouldReturnFalse() {
    // Arrange
    Put put = // 创建Put操作对象
        Put.newBuilder() // 使用构建器模式创建Put
            .table("test") // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .intValue(ANY_NAME_3, ANY_INT_3) // 设置第三列的整数值
            .build(); // 构建Put对象

    MergedResult mergedResult = new MergedResult(Optional.of(result), put, TABLE_METADATA); // 创建MergedResult对象，合并result和put
    Result another = new ResultImpl(Collections.emptyMap(), TABLE_METADATA);

    // Act Assert
    assertThat(mergedResult.equals(another)).isFalse();
  }
}
