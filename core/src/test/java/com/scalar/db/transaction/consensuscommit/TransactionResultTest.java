package com.scalar.db.transaction.consensuscommit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.google.common.collect.ImmutableMap;
import com.scalar.db.api.Result;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.api.TransactionState;
import com.scalar.db.common.ResultImpl;
import com.scalar.db.io.BigIntColumn;
import com.scalar.db.io.BigIntValue;
import com.scalar.db.io.Column;
import com.scalar.db.io.DataType;
import com.scalar.db.io.IntColumn;
import com.scalar.db.io.IntValue;
import com.scalar.db.io.Key;
import com.scalar.db.io.TextColumn;
import com.scalar.db.io.TextValue;
import com.scalar.db.io.Value;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

public class TransactionResultTest { // 测试TransactionResult类的单元测试类，用于验证共识提交事务结果的各种行为，包括结果解析、状态判断、值获取等功能
  private static final String ANY_ID_1 = "id1"; // 事务ID常量1，用于测试第一个事务标识符
  private static final String ANY_ID_2 = "id2"; // 事务ID常量2，用于测试第二个事务标识符
  private static final long ANY_TIME_1 = 100; // 时间戳常量1，用于测试第一个时间点
  private static final long ANY_TIME_2 = 200; // 时间戳常量2，用于测试第二个时间点
  private static final long ANY_TIME_3 = 300; // 时间戳常量3，用于测试第三个时间点
  private static final long ANY_TIME_4 = 400; // 时间戳常量4，用于测试第四个时间点
  private static final String ANY_NAME_1 = "name1"; // 列名常量1，用于测试第一个列名
  private static final String ANY_NAME_2 = "name2"; // 列名常量2，用于测试第二个列名
  private static final String ANY_NAME_3 = "name3"; // 列名常量3，用于测试第三个列名
  private static final String ANY_TEXT_1 = "text1"; // 文本值常量1，用于测试第一个文本值
  private static final String ANY_TEXT_2 = "text2"; // 文本值常量2，用于测试第二个文本值
  private static final int ANY_INT_1 = 100; // 整数值常量1，用于测试第一个整数值
  private static final int ANY_INT_2 = 200; // 整数值常量2，用于测试第二个整数值
  private static final int ANY_VERSION_1 = 1; // 版本号常量1，用于测试第一个版本号
  private static final int ANY_VERSION_2 = 2; // 版本号常量2，用于测试第二个版本号

  private static final TableMetadata TABLE_METADATA = // 构建事务表元数据的静态常量，包含表的列定义和主键信息
      ConsensusCommitUtils.buildTransactionTableMetadata( // 使用ConsensusCommitUtils工具类构建事务表元数据
          TableMetadata.newBuilder() // 创建表元数据构建器
              .addColumn(ANY_NAME_1, DataType.TEXT) // 添加第一个列，类型为TEXT
              .addColumn(ANY_NAME_2, DataType.TEXT) // 添加第二个列，类型为TEXT
              .addColumn(ANY_NAME_3, DataType.INT) // 添加第三个列，类型为INT
              .addPartitionKey(ANY_NAME_1) // 设置第一个列为分区键
              .addClusteringKey(ANY_NAME_2) // 设置第二个列为聚类键
              .build()); // 构建表元数据

  private TransactionResult prepareResult() { // 准备一个包含完整事务元数据的TransactionResult对象，用于测试正常场景
    return new TransactionResult( // 创建TransactionResult实例，包装ResultImpl对象
        new ResultImpl( // 创建ResultImpl实例，包含完整的列数据
            ImmutableMap.<String, Column<?>>builder() // 创建不可变Map构建器，存储列名到列对象的映射
                .put(ANY_NAME_1, TextColumn.of(ANY_NAME_1, ANY_TEXT_1)) // 添加第一个文本列
                .put(ANY_NAME_2, TextColumn.of(ANY_NAME_2, ANY_TEXT_2)) // 添加第二个文本列
                .put(ANY_NAME_3, IntColumn.of(ANY_NAME_3, ANY_INT_2)) // 添加第三个整数列
                .put(Attribute.ID, TextColumn.of(Attribute.ID, ANY_ID_2)) // 添加事务ID属性列
                .put(Attribute.PREPARED_AT, BigIntColumn.of(Attribute.PREPARED_AT, ANY_TIME_3)) // 添加准备时间属性列
                .put(Attribute.COMMITTED_AT, BigIntColumn.of(Attribute.COMMITTED_AT, ANY_TIME_4)) // 添加提交时间属性列
                .put( // 添加事务状态属性列
                    Attribute.STATE,
                    IntColumn.of(Attribute.STATE, TransactionState.COMMITTED.get())) // 状态为已提交
                .put(Attribute.VERSION, IntColumn.of(Attribute.VERSION, ANY_VERSION_2)) // 添加版本号属性列
                .put( // 添加修改前的第三个列值
                    Attribute.BEFORE_PREFIX + ANY_NAME_3,
                    IntColumn.of(Attribute.BEFORE_PREFIX + ANY_NAME_3, ANY_INT_1)) // 使用BEFORE_PREFIX前缀标识修改前值
                .put(Attribute.BEFORE_ID, TextColumn.of(Attribute.BEFORE_ID, ANY_ID_1)) // 添加修改前的事务ID
                .put( // 添加修改前的准备时间
                    Attribute.BEFORE_PREPARED_AT,
                    BigIntColumn.of(Attribute.BEFORE_PREPARED_AT, ANY_TIME_1)) // 使用BEFORE_PREFIX前缀
                .put( // 添加修改前的提交时间
                    Attribute.BEFORE_COMMITTED_AT,
                    BigIntColumn.of(Attribute.BEFORE_COMMITTED_AT, ANY_TIME_2)) // 使用BEFORE_PREFIX前缀
                .put( // 添加修改前的事务状态
                    Attribute.BEFORE_STATE,
                    IntColumn.of(Attribute.BEFORE_STATE, TransactionState.COMMITTED.get())) // 状态为已提交
                .put( // 添加修改前的版本号
                    Attribute.BEFORE_VERSION, IntColumn.of(Attribute.BEFORE_VERSION, ANY_VERSION_1)) // 使用BEFORE_PREFIX前缀
                .build(), // 构建不可变Map
            TABLE_METADATA)); // 传入表元数据
  }

  private TransactionResult prepareResultWithNullMetadata() { // 准备一个事务元数据为null的TransactionResult对象，用于测试元数据为空的场景
    return new TransactionResult( // 创建TransactionResult实例
        new ResultImpl( // 创建ResultImpl实例，事务元数据列值为null
            ImmutableMap.<String, Column<?>>builder() // 创建不可变Map构建器
                .put(ANY_NAME_1, TextColumn.of(ANY_NAME_1, ANY_TEXT_1)) // 添加第一个文本列
                .put(ANY_NAME_2, TextColumn.of(ANY_NAME_2, ANY_TEXT_2)) // 添加第二个文本列
                .put(ANY_NAME_3, IntColumn.of(ANY_NAME_3, ANY_INT_2)) // 添加第三个整数列
                .put(Attribute.ID, TextColumn.ofNull(Attribute.ID)) // 添加null值的事务ID列
                .put(Attribute.PREPARED_AT, BigIntColumn.ofNull(Attribute.PREPARED_AT)) // 添加null值的准备时间列
                .put(Attribute.COMMITTED_AT, BigIntColumn.ofNull(Attribute.COMMITTED_AT)) // 添加null值的提交时间列
                .put(Attribute.STATE, IntColumn.ofNull(Attribute.STATE)) // 添加null值的事务状态列
                .put(Attribute.VERSION, IntColumn.ofNull(Attribute.VERSION)) // 添加null值的版本号列
                .put( // 添加修改前的第三个列值（非null）
                    Attribute.BEFORE_PREFIX + ANY_NAME_3,
                    IntColumn.of(Attribute.BEFORE_PREFIX + ANY_NAME_3, ANY_INT_1)) // 使用BEFORE_PREFIX前缀
                .put(Attribute.BEFORE_ID, TextColumn.ofNull(Attribute.BEFORE_ID)) // 添加null值的修改前ID
                .put( // 添加null值的修改前准备时间
                    Attribute.BEFORE_PREPARED_AT, BigIntColumn.ofNull(Attribute.BEFORE_PREPARED_AT)) // 使用BEFORE_PREFIX前缀
                .put( // 添加null值的修改前提交时间
                    Attribute.BEFORE_COMMITTED_AT,
                    BigIntColumn.ofNull(Attribute.BEFORE_COMMITTED_AT)) // 使用BEFORE_PREFIX前缀
                .put(Attribute.BEFORE_STATE, IntColumn.ofNull(Attribute.BEFORE_STATE)) // 添加null值的修改前状态
                .put(Attribute.BEFORE_VERSION, IntColumn.ofNull(Attribute.BEFORE_VERSION)) // 添加null值的修改前版本号
                .build(), // 构建不可变Map
            TABLE_METADATA)); // 传入表元数据
  }

  @Test
  public void getPartitionKey_ResultGiven_ShouldReturnCorrectKey() { // 测试获取分区键的方法，验证能正确返回表的分区键
    // Arrange
    TransactionResult result = prepareResult(); // 准备测试用的TransactionResult对象

    // Act
    Optional<Key> actual = result.getPartitionKey(); // 调用getPartitionKey方法获取分区键

    // Assert
    assertThat(actual).isEqualTo(Optional.of(Key.ofText(ANY_NAME_1, ANY_TEXT_1))); // 验证返回的分区键是否正确
  }

  @Test
  public void getClusteringKey_ResultGiven_ShouldReturnCorrectKey() { // 测试获取聚类键的方法，验证能正确返回表的聚类键
    // Arrange
    TransactionResult result = prepareResult(); // 准备测试用的TransactionResult对象

    // Act
    Optional<Key> actual = result.getClusteringKey(); // 调用getClusteringKey方法获取聚类键

    // Assert
    assertThat(actual).isEqualTo(Optional.of(Key.ofText(ANY_NAME_2, ANY_TEXT_2))); // 验证返回的聚类键是否正确
  }

  @Test
  public void getValue_ResultGiven_ShouldReturnCorrectValue() { // 测试获取值的方法，验证能正确返回所有列的值，包括普通列和事务元数据列
    // Arrange
    TransactionResult result = prepareResult(); // 准备测试用的TransactionResult对象

    // Act Assert
    assertThat(result.getValue(ANY_NAME_1)) // 验证第一个文本列的值
        .isEqualTo(Optional.of(new TextValue(ANY_NAME_1, ANY_TEXT_1))); // 期望返回对应的TextValue
    assertThat(result.getValue(ANY_NAME_2)) // 验证第二个文本列的值
        .isEqualTo(Optional.of(new TextValue(ANY_NAME_2, ANY_TEXT_2))); // 期望返回对应的TextValue
    assertThat(result.getValue(ANY_NAME_3)) // 验证第三个整数列的值
        .isEqualTo(Optional.of(new IntValue(ANY_NAME_3, ANY_INT_2))); // 期望返回对应的IntValue
    assertThat(result.getValue(Attribute.ID)) // 验证事务ID属性的值
        .isEqualTo(Optional.of(new TextValue(Attribute.ID, ANY_ID_2))); // 期望返回对应的事务ID
    assertThat(result.getValue(Attribute.PREPARED_AT)) // 验证准备时间属性的值
        .isEqualTo(Optional.of(new BigIntValue(Attribute.PREPARED_AT, ANY_TIME_3))); // 期望返回准备时间戳
    assertThat(result.getValue(Attribute.COMMITTED_AT)) // 验证提交时间属性的值
        .isEqualTo(Optional.of(new BigIntValue(Attribute.COMMITTED_AT, ANY_TIME_4))); // 期望返回提交时间戳
    assertThat(result.getValue(Attribute.STATE)) // 验证事务状态属性的值
        .isEqualTo(Optional.of(new IntValue(Attribute.STATE, TransactionState.COMMITTED.get()))); // 期望返回已提交状态
    assertThat(result.getValue(Attribute.VERSION)) // 验证版本号属性的值
        .isEqualTo(Optional.of(new IntValue(Attribute.VERSION, ANY_VERSION_2))); // 期望返回版本号
    assertThat(result.getValue(Attribute.BEFORE_PREFIX + ANY_NAME_3)) // 验证修改前第三个列的值
        .isEqualTo(Optional.of(new IntValue(Attribute.BEFORE_PREFIX + ANY_NAME_3, ANY_INT_1))); // 期望返回修改前的整数值
    assertThat(result.getValue(Attribute.BEFORE_ID)) // 验证修改前事务ID的值
        .isEqualTo(Optional.of(new TextValue(Attribute.BEFORE_ID, ANY_ID_1))); // 期望返回修改前的事务ID
    assertThat(result.getValue(Attribute.BEFORE_PREPARED_AT)) // 验证修改前准备时间的值
        .isEqualTo(Optional.of(new BigIntValue(Attribute.BEFORE_PREPARED_AT, ANY_TIME_1))); // 期望返回修改前的准备时间戳
    assertThat(result.getValue(Attribute.BEFORE_COMMITTED_AT)) // 验证修改前提交时间的值
        .isEqualTo(Optional.of(new BigIntValue(Attribute.BEFORE_COMMITTED_AT, ANY_TIME_2))); // 期望返回修改前的提交时间戳
    assertThat(result.getValue(Attribute.BEFORE_STATE)) // 验证修改前事务状态的值
        .isEqualTo( // 期望返回修改前的已提交状态
            Optional.of(new IntValue(Attribute.BEFORE_STATE, TransactionState.COMMITTED.get())));
    assertThat(result.getValue(Attribute.BEFORE_VERSION)) // 验证修改前版本号的值
        .isEqualTo(Optional.of(new IntValue(Attribute.BEFORE_VERSION, ANY_VERSION_1))); // 期望返回修改前的版本号

    assertThat(result.getContainedColumnNames()) // 验证包含的所有列名
        .isEqualTo( // 期望返回包含所有列名的Set集合
            new HashSet<>(
                Arrays.asList(
                    ANY_NAME_1, // 第一个列名
                    ANY_NAME_2, // 第二个列名
                    ANY_NAME_3, // 第三个列名
                    Attribute.ID, // 事务ID属性
                    Attribute.PREPARED_AT, // 准备时间属性
                    Attribute.COMMITTED_AT, // 提交时间属性
                    Attribute.STATE, // 事务状态属性
                    Attribute.VERSION, // 版本号属性
                    Attribute.BEFORE_PREFIX + ANY_NAME_3, // 修改前第三个列名
                    Attribute.BEFORE_ID, // 修改前事务ID
                    Attribute.BEFORE_PREPARED_AT, // 修改前准备时间
                    Attribute.BEFORE_COMMITTED_AT, // 修改前提交时间
                    Attribute.BEFORE_STATE, // 修改前事务状态
                    Attribute.BEFORE_VERSION))); // 修改前版本号

    assertThat(result.contains(ANY_NAME_1)).isTrue(); // 验证包含第一个列名
    assertThat(result.isNull(ANY_NAME_1)).isFalse(); // 验证第一个列值不为null
    assertThat(result.getText(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 验证第一个列的文本值
    assertThat(result.getAsObject(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 验证第一个列的对象值

    assertThat(result.contains(ANY_NAME_2)).isTrue(); // 验证包含第二个列名
    assertThat(result.isNull(ANY_NAME_2)).isFalse(); // 验证第二个列值不为null
    assertThat(result.getText(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 验证第二个列的文本值
    assertThat(result.getAsObject(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 验证第二个列的对象值

    assertThat(result.contains(ANY_NAME_3)).isTrue(); // 验证包含第三个列名
    assertThat(result.isNull(ANY_NAME_3)).isFalse(); // 验证第三个列值不为null
    assertThat(result.getInt(ANY_NAME_3)).isEqualTo(ANY_INT_2); // 验证第三个列的整数值
    assertThat(result.getAsObject(ANY_NAME_3)).isEqualTo(ANY_INT_2); // 验证第三个列的对象值

    assertThat(result.contains(Attribute.ID)).isTrue(); // 验证包含事务ID属性
    assertThat(result.isNull(Attribute.ID)).isFalse(); // 验证事务ID值不为null
    assertThat(result.getText(Attribute.ID)).isEqualTo(ANY_ID_2); // 验证事务ID的文本值
    assertThat(result.getAsObject(Attribute.ID)).isEqualTo(ANY_ID_2); // 验证事务ID的对象值

    assertThat(result.contains(Attribute.PREPARED_AT)).isTrue(); // 验证包含准备时间属性
    assertThat(result.isNull(Attribute.PREPARED_AT)).isFalse(); // 验证准备时间值不为null
    assertThat(result.getBigInt(Attribute.PREPARED_AT)).isEqualTo(ANY_TIME_3); // 验证准备时间的大整数
    assertThat(result.getAsObject(Attribute.PREPARED_AT)).isEqualTo(ANY_TIME_3); // 验证准备时间的对象值

    assertThat(result.contains(Attribute.COMMITTED_AT)).isTrue(); // 验证包含提交时间属性
    assertThat(result.isNull(Attribute.COMMITTED_AT)).isFalse(); // 验证提交时间值不为null
    assertThat(result.getBigInt(Attribute.COMMITTED_AT)).isEqualTo(ANY_TIME_4); // 验证提交时间的大整数
    assertThat(result.getAsObject(Attribute.COMMITTED_AT)).isEqualTo(ANY_TIME_4); // 验证提交时间的对象值

    assertThat(result.contains(Attribute.STATE)).isTrue(); // 验证包含事务状态属性
    assertThat(result.isNull(Attribute.STATE)).isFalse(); // 验证事务状态值不为null
    assertThat(result.getInt(Attribute.STATE)).isEqualTo(TransactionState.COMMITTED.get()); // 验证事务状态的整数值
    assertThat(result.getAsObject(Attribute.STATE)).isEqualTo(TransactionState.COMMITTED.get()); // 验证事务状态的对象值

    assertThat(result.contains(Attribute.VERSION)).isTrue(); // 验证包含版本号属性
    assertThat(result.isNull(Attribute.VERSION)).isFalse(); // 验证版本号值不为null
    assertThat(result.getInt(Attribute.VERSION)).isEqualTo(ANY_VERSION_2); // 验证版本号的整数值
    assertThat(result.getAsObject(Attribute.VERSION)).isEqualTo(ANY_VERSION_2); // 验证版本号的对象值

    assertThat(result.contains(Attribute.BEFORE_PREFIX + ANY_NAME_3)).isTrue(); // 验证包含修改前第三个列名
    assertThat(result.isNull(Attribute.BEFORE_PREFIX + ANY_NAME_3)).isFalse(); // 验证修改前第三个列值不为null
    assertThat(result.getInt(Attribute.BEFORE_PREFIX + ANY_NAME_3)).isEqualTo(ANY_INT_1); // 验证修改前第三个列的整数值
    assertThat(result.getAsObject(Attribute.BEFORE_PREFIX + ANY_NAME_3)).isEqualTo(ANY_INT_1); // 验证修改前第三个列的对象值

    assertThat(result.contains(Attribute.BEFORE_ID)).isTrue(); // 验证包含修改前事务ID
    assertThat(result.isNull(Attribute.BEFORE_ID)).isFalse(); // 验证修改前事务ID值不为null
    assertThat(result.getText(Attribute.BEFORE_ID)).isEqualTo(ANY_ID_1); // 验证修改前事务ID的文本值
    assertThat(result.getAsObject(Attribute.BEFORE_ID)).isEqualTo(ANY_ID_1); // 验证修改前事务ID的对象值

    assertThat(result.contains(Attribute.BEFORE_PREPARED_AT)).isTrue(); // 验证包含修改前准备时间
    assertThat(result.isNull(Attribute.BEFORE_PREPARED_AT)).isFalse(); // 验证修改前准备时间值不为null
    assertThat(result.getBigInt(Attribute.BEFORE_PREPARED_AT)).isEqualTo(ANY_TIME_1); // 验证修改前准备时间的大整数
    assertThat(result.getAsObject(Attribute.BEFORE_PREPARED_AT)).isEqualTo(ANY_TIME_1); // 验证修改前准备时间的对象值

    assertThat(result.contains(Attribute.BEFORE_COMMITTED_AT)).isTrue(); // 验证包含修改前提交时间
    assertThat(result.isNull(Attribute.BEFORE_COMMITTED_AT)).isFalse(); // 验证修改前提交时间值不为null
    assertThat(result.getBigInt(Attribute.BEFORE_COMMITTED_AT)).isEqualTo(ANY_TIME_2); // 验证修改前提交时间的大整数
    assertThat(result.getAsObject(Attribute.BEFORE_COMMITTED_AT)).isEqualTo(ANY_TIME_2); // 验证修改前提交时间的对象值

    assertThat(result.contains(Attribute.BEFORE_STATE)).isTrue(); // 验证包含修改前事务状态
    assertThat(result.isNull(Attribute.BEFORE_STATE)).isFalse(); // 验证修改前事务状态值不为null
    assertThat(result.getInt(Attribute.BEFORE_STATE)).isEqualTo(TransactionState.COMMITTED.get()); // 验证修改前事务状态的整数值
    assertThat(result.getAsObject(Attribute.BEFORE_STATE)) // 验证修改前事务状态的对象值
        .isEqualTo(TransactionState.COMMITTED.get()); // 期望返回已提交状态

    assertThat(result.contains(Attribute.BEFORE_VERSION)).isTrue(); // 验证包含修改前版本号
    assertThat(result.isNull(Attribute.BEFORE_VERSION)).isFalse(); // 验证修改前版本号值不为null
    assertThat(result.getInt(Attribute.BEFORE_VERSION)).isEqualTo(ANY_VERSION_1); // 验证修改前版本号的整数值
    assertThat(result.getAsObject(Attribute.BEFORE_VERSION)).isEqualTo(ANY_VERSION_1); // 验证修改前版本号的对象值
  }

  @Test
  public void getValues_ResultGiven_ShouldReturnCorrectValues() { // 测试获取所有值的方法，验证能正确返回所有列的值映射
    // Arrange
    Result given = prepareResult(); // 准备原始Result对象作为期望值
    TransactionResult result = prepareResult(); // 准备TransactionResult对象作为测试对象

    // Act
    Map<String, Value<?>> values = result.getValues(); // 调用getValues方法获取所有值的Map

    // Assert
    assertThat(values.size()).isEqualTo(given.getValues().size()); // 验证返回的Map大小与原始Result一致
    given.getValues().forEach((k, v) -> assertThat(values.get(v.getName())).isEqualTo(v)); // 验证每个值都与原始Result的值相等
  }

  @Test
  public void equals_SameResultGiven_ShouldReturnTrue() { // 测试equals方法，验证相同的结果对象应该返回true
    // Arrange
    TransactionResult result = prepareResult(); // 准备第一个TransactionResult对象
    TransactionResult another = prepareResult(); // 准备第二个相同的TransactionResult对象

    // Act
    boolean isEqual = result.equals(another); // 调用equals方法比较两个对象

    // Assert
    assertThat(isEqual).isTrue(); // 验证equals返回true
  }

  @Test
  public void equals_DifferentResultGiven_ShouldReturnFalse() { // 测试equals方法，验证不同的结果对象应该返回false
    // Arrange
    TransactionResult result = prepareResult(); // 准备第一个TransactionResult对象
    TransactionResult another = new TransactionResult(mock(Result.class)); // 准备第二个不同的TransactionResult对象，使用mock的Result

    // Act
    boolean isEqual = result.equals(another); // 调用equals方法比较两个对象

    // Assert
    assertThat(isEqual).isFalse(); // 验证equals返回false
  }

  @Test
  public void getTransactionId_ResultGiven_ShouldReturnCorrectId() { // 测试获取事务ID的方法，验证能正确返回事务ID
    // Arrange
    TransactionResult result = prepareResult(); // 准备测试用的TransactionResult对象

    // Act
    String id = result.getId(); // 调用getId方法获取事务ID

    // Assert
    assertThat(id).isEqualTo(ANY_ID_2); // 验证返回的事务ID是否正确
  }

  @Test
  public void getTransactionState_ResultGiven_ShouldReturnCorrectState() { // 测试获取事务状态的方法，验证能正确返回事务状态
    // Arrange
    TransactionResult result = prepareResult(); // 准备测试用的TransactionResult对象

    // Act
    TransactionState state = result.getState(); // 调用getState方法获取事务状态

    // Assert
    assertThat(state).isEqualTo(TransactionState.COMMITTED); // 验证返回的事务状态为已提交
  }

  @Test
  public void getTransactionState_ResultWithNullMetadataGiven_ShouldReturnCorrectState() { // 测试获取事务状态的方法，验证当元数据为null时能正确返回事务状态
    // Arrange
    TransactionResult result = prepareResultWithNullMetadata(); // 准备元数据为null的TransactionResult对象

    // Act
    TransactionState state = result.getState(); // 调用getState方法获取事务状态

    // Assert
    assertThat(state).isEqualTo(TransactionState.COMMITTED); // 验证返回的事务状态为已提交
  }

  @Test
  public void getTransactionVersion_ResultGiven_ShouldReturnCorrectVersion() { // 测试获取事务版本号的方法，验证能正确返回版本号
    // Arrange
    TransactionResult result = prepareResult(); // 准备测试用的TransactionResult对象

    // Act
    int version = result.getVersion(); // 调用getVersion方法获取版本号

    // Assert
    assertThat(version).isEqualTo(ANY_VERSION_2); // 验证返回的版本号是否正确
  }

  @Test
  public void isCommitted_ResultGiven_ShouldReturnCommitted() { // 测试判断事务是否已提交的方法，验证能正确判断事务状态
    // Arrange
    TransactionResult result = prepareResult(); // 准备测试用的TransactionResult对象

    // Act
    boolean isCommitted = result.isCommitted(); // 调用isCommitted方法判断事务是否已提交

    // Assert
    assertThat(isCommitted).isTrue(); // 验证返回true表示事务已提交
  }

  @Test
  public void equals_ResultImplWithSameValuesGiven_ShouldReturnTrue() { // 测试equals方法，验证ResultImpl与TransactionResult在值相同时应该返回true
    // Arrange
    Result r1 = // 创建ResultImpl对象作为第一个比较对象
        new ResultImpl( // 使用ResultImpl构造函数
            ImmutableMap.<String, Column<?>>builder() // 创建不可变Map构建器
                .put(ANY_NAME_1, TextColumn.of(ANY_NAME_1, ANY_TEXT_1)) // 添加第一个文本列
                .put(ANY_NAME_2, TextColumn.of(ANY_NAME_2, ANY_TEXT_2)) // 添加第二个文本列
                .put(ANY_NAME_3, IntColumn.of(ANY_NAME_3, ANY_INT_2)) // 添加第三个整数列
                .put(Attribute.ID, TextColumn.of(Attribute.ID, ANY_ID_2)) // 添加事务ID列
                .put(Attribute.PREPARED_AT, BigIntColumn.of(Attribute.PREPARED_AT, ANY_TIME_3)) // 添加准备时间列
                .put(Attribute.COMMITTED_AT, BigIntColumn.of(Attribute.COMMITTED_AT, ANY_TIME_4)) // 添加提交时间列
                .put( // 添加事务状态列
                    Attribute.STATE,
                    IntColumn.of(Attribute.STATE, TransactionState.COMMITTED.get())) // 状态为已提交
                .put(Attribute.VERSION, IntColumn.of(Attribute.VERSION, ANY_VERSION_2)) // 添加版本号列
                .put( // 添加修改前第三个列值
                    Attribute.BEFORE_PREFIX + ANY_NAME_3,
                    IntColumn.of(Attribute.BEFORE_PREFIX + ANY_NAME_3, ANY_INT_1)) // 使用BEFORE_PREFIX前缀
                .put(Attribute.BEFORE_ID, TextColumn.of(Attribute.BEFORE_ID, ANY_ID_1)) // 添加修改前ID列
                .put( // 添加修改前准备时间列
                    Attribute.BEFORE_PREPARED_AT,
                    BigIntColumn.of(Attribute.BEFORE_PREPARED_AT, ANY_TIME_1)) // 使用BEFORE_PREFIX前缀
                .put( // 添加修改前提交时间列
                    Attribute.BEFORE_COMMITTED_AT,
                    BigIntColumn.of(Attribute.BEFORE_COMMITTED_AT, ANY_TIME_2)) // 使用BEFORE_PREFIX前缀
                .put( // 添加修改前事务状态列
                    Attribute.BEFORE_STATE,
                    IntColumn.of(Attribute.BEFORE_STATE, TransactionState.COMMITTED.get())) // 状态为已提交
                .put( // 添加修改前版本号列
                    Attribute.BEFORE_VERSION, IntColumn.of(Attribute.BEFORE_VERSION, ANY_VERSION_1)) // 使用BEFORE_PREFIX前缀
                .build(), // 构建不可变Map
            TABLE_METADATA); // 传入表元数据
    Result r2 = new TransactionResult(r1); // 创建TransactionResult对象包装r1作为第二个比较对象

    // Act Assert
    assertThat(r1.equals(r2)).isTrue(); // 验证r1和r2相等
  }

  @Test
  public void equals_ResultImplWithDifferentValuesGiven_ShouldReturnFalse() { // 测试equals方法，验证ResultImpl与TransactionResult在值不同时应该返回false
    // Arrange
    Result r1 = // 创建ResultImpl对象作为第一个比较对象
        new ResultImpl( // 使用ResultImpl构造函数
            ImmutableMap.<String, Column<?>>builder() // 创建不可变Map构建器
                .put(ANY_NAME_1, TextColumn.of(ANY_NAME_1, ANY_TEXT_1)) // 添加第一个文本列
                .put(ANY_NAME_2, TextColumn.of(ANY_NAME_2, ANY_TEXT_2)) // 添加第二个文本列
                .put(ANY_NAME_3, IntColumn.of(ANY_NAME_3, ANY_INT_2)) // 添加第三个整数列
                .put(Attribute.ID, TextColumn.of(Attribute.ID, ANY_ID_2)) // 添加事务ID列
                .put(Attribute.PREPARED_AT, BigIntColumn.of(Attribute.PREPARED_AT, ANY_TIME_3)) // 添加准备时间列
                .put(Attribute.COMMITTED_AT, BigIntColumn.of(Attribute.COMMITTED_AT, ANY_TIME_4)) // 添加提交时间列
                .put( // 添加事务状态列
                    Attribute.STATE,
                    IntColumn.of(Attribute.STATE, TransactionState.COMMITTED.get())) // 状态为已提交
                .put(Attribute.VERSION, IntColumn.of(Attribute.VERSION, ANY_VERSION_2)) // 添加版本号列
                .put( // 添加修改前第三个列值
                    Attribute.BEFORE_PREFIX + ANY_NAME_3,
                    IntColumn.of(Attribute.BEFORE_PREFIX + ANY_NAME_3, ANY_INT_1)) // 使用BEFORE_PREFIX前缀
                .put(Attribute.BEFORE_ID, TextColumn.of(Attribute.BEFORE_ID, ANY_ID_1)) // 添加修改前ID列
                .put( // 添加修改前准备时间列
                    Attribute.BEFORE_PREPARED_AT,
                    BigIntColumn.of(Attribute.BEFORE_PREPARED_AT, ANY_TIME_1)) // 使用BEFORE_PREFIX前缀
                .put( // 添加修改前提交时间列
                    Attribute.BEFORE_COMMITTED_AT,
                    BigIntColumn.of(Attribute.BEFORE_COMMITTED_AT, ANY_TIME_2)) // 使用BEFORE_PREFIX前缀
                .put( // 添加修改前事务状态列
                    Attribute.BEFORE_STATE,
                    IntColumn.of(Attribute.BEFORE_STATE, TransactionState.COMMITTED.get())) // 状态为已提交
                .put( // 添加修改前版本号列
                    Attribute.BEFORE_VERSION, IntColumn.of(Attribute.BEFORE_VERSION, ANY_VERSION_1)) // 使用BEFORE_PREFIX前缀
                .build(), // 构建不可变Map
            TABLE_METADATA); // 传入表元数据
    Map<String, Column<?>> emptyValues = Collections.emptyMap(); // 创建空的列值Map
    Result r2 = new TransactionResult(new ResultImpl(emptyValues, TABLE_METADATA)); // 创建包含空值的TransactionResult对象

    // Act Assert
    assertThat(r1.equals(r2)).isFalse(); // 验证r1和r2不相等
  }
} // 测试类结束
