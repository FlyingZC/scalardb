package com.scalar.db.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.scalar.db.api.Result;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.io.Column;
import com.scalar.db.io.DataType;
import com.scalar.db.io.IntColumn;
import com.scalar.db.io.Key;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class ProjectedResultTest { // 测试ProjectedResult类的单元测试类，用于验证投影结果的各种行为

  private static final String ACCOUNT_ID = "account_id"; // 定义账户ID列名常量
  private static final String ACCOUNT_TYPE = "account_type"; // 定义账户类型列名常量
  private static final String BALANCE = "balance"; // 定义余额列名常量

  private static final TableMetadata TABLE_METADATA = // 构建表元数据，包含三列INT类型，account_id为分区键，account_type为聚类键
      TableMetadata.newBuilder()
          .addColumn(ACCOUNT_ID, DataType.INT) // 添加account_id列，类型为INT
          .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加account_type列，类型为INT
          .addColumn(BALANCE, DataType.INT) // 添加balance列，类型为INT
          .addPartitionKey(ACCOUNT_ID) // 设置account_id为分区键
          .addClusteringKey(ACCOUNT_TYPE) // 设置account_type为聚类键
          .build(); // 构建表元数据对象

  private static final IntColumn ACCOUNT_ID_COLUMN = IntColumn.of(ACCOUNT_ID, 0); // 创建account_id列对象，值为0
  private static final IntColumn ACCOUNT_TYPE_COLUMN = IntColumn.of(ACCOUNT_TYPE, 1); // 创建account_type列对象，值为1
  private static final IntColumn BALANCE_COLUMN = IntColumn.of(BALANCE, 2); // 创建balance列对象，值为2

  private Result result; // 声明结果对象成员变量，用于测试

  @BeforeEach // 在每个测试方法执行前调用
  public void setUp() { // 测试前置设置方法，初始化测试数据
    // Arrange // 准备阶段注释
    Map<String, Column<?>> columns = // 创建列映射，包含三列数据
        ImmutableMap.<String, Column<?>>builder() // 使用不可变Map构建器
            .put(ACCOUNT_ID, ACCOUNT_ID_COLUMN) // 放入account_id列
            .put(ACCOUNT_TYPE, ACCOUNT_TYPE_COLUMN) // 放入account_type列
            .put(BALANCE, BALANCE_COLUMN) // 放入balance列
            .build(); // 构建不可变Map

    result = new ResultImpl(columns, TABLE_METADATA); // 创建ResultImpl实例，用于测试
  }

  @Test // 标记为测试方法
  public void getPartitionKey_RequiredValuesGiven_ShouldReturnPartitionKey() { // 测试方法：当提供必需值时，getPartitionKey应返回分区键
    // Arrange // 准备阶段注释
    ProjectedResult projectedResult = new ProjectedResult(result, Collections.emptyList()); // 创建空的投影结果对象

    // Act // 执行阶段注释
    Optional<Key> key = projectedResult.getPartitionKey(); // 获取分区键

    // Assert // 断言阶段注释
    assertThat(key.isPresent()).isTrue(); // 验证分区键存在
    assertThat(key.get().getColumns().size()).isEqualTo(1); // 验证分区键包含1列
    assertThat(key.get().getIntValue(0)).isEqualTo(0); // 验证分区键的第一列值为0
  }

  @Test // 标记为测试方法
  public void getClusteringKey_RequiredValuesGiven_ShouldReturnPartitionKey() { // 测试方法：当提供必需值时，getClusteringKey应返回聚类键
    // Arrange // 准备阶段注释
    ProjectedResult projectedResult = new ProjectedResult(result, Collections.emptyList()); // 创建空的投影结果对象

    // Act // 执行阶段注释
    Optional<Key> key = projectedResult.getClusteringKey(); // 获取聚类键

    // Assert // 断言阶段注释
    assertThat(key.isPresent()).isTrue(); // 验证聚类键存在
    assertThat(key.get().getColumns().size()).isEqualTo(1); // 验证聚类键包含1列
    assertThat(key.get().getIntValue(0)).isEqualTo(1); // 验证聚类键的第一列值为1
  }

  @Test // 标记为测试方法
  public void getPartitionKey_NotRequiredValuesGiven_ShouldThrowIllegalStateException() { // 测试方法：当未提供必需值时，getPartitionKey应抛出IllegalStateException
    // Arrange // 准备阶段注释
    ProjectedResult projectedResult = new ProjectedResult(result, ImmutableList.of(BALANCE)); // 创建只投影balance列的投影结果对象

    // Act // 执行阶段注释
    Throwable thrown = catchThrowable(projectedResult::getPartitionKey); // 捕获调用getPartitionKey时抛出的异常

    // Assert // 断言阶段注释
    assertThat(thrown).isInstanceOf(IllegalStateException.class); // 验证抛出的是IllegalStateException异常
  }

  @Test // 标记为测试方法
  public void getClusteringKey_NotRequiredValuesGiven_ShouldThrowIllegalStateException() { // 测试方法：当未提供必需值时，getClusteringKey应抛出IllegalStateException
    // Arrange // 准备阶段注释
    ProjectedResult projectedResult = new ProjectedResult(result, ImmutableList.of(BALANCE)); // 创建只投影balance列的投影结果对象

    // Act // 执行阶段注释
    Throwable thrown = catchThrowable(projectedResult::getClusteringKey); // 捕获调用getClusteringKey时抛出的异常

    // Assert // 断言阶段注释
    assertThat(thrown).isInstanceOf(IllegalStateException.class); // 验证抛出的是IllegalStateException异常
  }

  @Test // 标记为测试方法
  public void getClusteringKey_WithoutClusteringKeySchemaGiven_ShouldReturnEmpty() { // 测试方法：当表元数据中没有聚类键时，getClusteringKey应返回空Optional
    // Arrange // 准备阶段注释
    Map<String, Column<?>> columns = // 创建列映射，包含三列数据
        ImmutableMap.<String, Column<?>>builder() // 使用不可变Map构建器
            .put(ACCOUNT_ID, ACCOUNT_ID_COLUMN) // 放入account_id列
            .put(ACCOUNT_TYPE, ACCOUNT_TYPE_COLUMN) // 放入account_type列
            .put(BALANCE, BALANCE_COLUMN) // 放入balance列
            .build(); // 构建不可变Map
    result = // 重新创建ResultImpl实例，使用没有聚类键的表元数据
        new ResultImpl(
            columns,
            TableMetadata.newBuilder() // 构建新的表元数据
                .addColumn(ACCOUNT_ID, DataType.INT) // 添加account_id列
                .addColumn(BALANCE, DataType.INT) // 添加balance列
                .addPartitionKey(ACCOUNT_ID) // 设置account_id为分区键（没有聚类键）
                .build()); // 构建表元数据对象
    ProjectedResult projectedResult = new ProjectedResult(result, ImmutableList.of()); // 创建空的投影结果对象

    // Act // 执行阶段注释
    Optional<Key> key = projectedResult.getClusteringKey(); // 获取聚类键

    // Assert // 断言阶段注释
    assertThat(key.isPresent()).isFalse(); // 验证聚类键不存在（返回空Optional）
  }

  @Test // 标记为测试方法
  public void withoutProjections_ShouldContainAllColumns() { // 测试方法：不使用投影时，应包含所有列
    // Arrange // 准备阶段注释
    ProjectedResult projectedResult = new ProjectedResult(result, Collections.emptyList()); // 创建空的投影结果对象

    // Act Assert // 执行和断言阶段注释
    assertThat(projectedResult.getColumns().keySet()) // 验证列名集合
        .containsOnly(ACCOUNT_ID, ACCOUNT_TYPE, BALANCE); // 只包含三列
    assertThat(projectedResult.getColumns().values()) // 验证列值集合
        .containsOnly(ACCOUNT_ID_COLUMN, ACCOUNT_TYPE_COLUMN, BALANCE_COLUMN); // 只包含三列的值
    assertThat(projectedResult.getContainedColumnNames()) // 验证包含的列名
        .containsOnly(ACCOUNT_ID, ACCOUNT_TYPE, BALANCE); // 只包含三列名

    assertThat(projectedResult.contains(ACCOUNT_ID)).isTrue(); // 验证包含account_id列
    assertThat(projectedResult.isNull(ACCOUNT_ID)).isFalse(); // 验证account_id列不为空
    assertThat(projectedResult.getInt(ACCOUNT_ID)).isEqualTo(0); // 验证account_id列值为0
    assertThat(projectedResult.getAsObject(ACCOUNT_ID)).isEqualTo(0); // 验证account_id列作为对象的值为0

    assertThat(projectedResult.contains(ACCOUNT_TYPE)).isTrue(); // 验证包含account_type列
    assertThat(projectedResult.isNull(ACCOUNT_TYPE)).isFalse(); // 验证account_type列不为空
    assertThat(projectedResult.getInt(ACCOUNT_TYPE)).isEqualTo(1); // 验证account_type列值为1
    assertThat(projectedResult.getAsObject(ACCOUNT_TYPE)).isEqualTo(1); // 验证account_type列作为对象的值为1

    assertThat(projectedResult.contains(BALANCE)).isTrue(); // 验证包含balance列
    assertThat(projectedResult.isNull(BALANCE)).isFalse(); // 验证balance列不为空
    assertThat(projectedResult.getInt(BALANCE)).isEqualTo(2); // 验证balance列值为2
    assertThat(projectedResult.getAsObject(BALANCE)).isEqualTo(2); // 验证balance列作为对象的值为2
  }

  @Test // 标记为测试方法
  public void withProjections_ShouldContainProjectedColumns() { // 测试方法：使用投影时，应只包含投影的列
    // Arrange // 准备阶段注释
    ProjectedResult projectedResult = // 创建投影结果对象，只投影account_id和balance列
        new ProjectedResult(result, Arrays.asList(ACCOUNT_ID, BALANCE));

    // Act Assert // 执行和断言阶段注释
    assertThat(projectedResult.getColumns().keySet()).containsOnly(ACCOUNT_ID, BALANCE); // 验证只包含account_id和balance列名
    assertThat(projectedResult.getColumns().values()) // 验证列值集合
        .containsOnly(ACCOUNT_ID_COLUMN, BALANCE_COLUMN); // 只包含account_id和balance列的值
    assertThat(projectedResult.getContainedColumnNames()) // 验证包含的列名
        .isEqualTo(new HashSet<>(Arrays.asList(ACCOUNT_ID, BALANCE))); // 等于account_id和balance的集合

    assertThat(projectedResult.contains(ACCOUNT_ID)).isTrue(); // 验证包含account_id列
    assertThat(projectedResult.isNull(ACCOUNT_ID)).isFalse(); // 验证account_id列不为空
    assertThat(projectedResult.getInt(ACCOUNT_ID)).isEqualTo(0); // 验证account_id列值为0
    assertThat(projectedResult.getAsObject(ACCOUNT_ID)).isEqualTo(0); // 验证account_id列作为对象的值为0

    assertThat(projectedResult.contains(ACCOUNT_TYPE)).isFalse(); // 验证不包含account_type列（因为未被投影）

    assertThat(projectedResult.contains(BALANCE)).isTrue(); // 验证包含balance列
    assertThat(projectedResult.isNull(BALANCE)).isFalse(); // 验证balance列不为空
    assertThat(projectedResult.getInt(BALANCE)).isEqualTo(2); // 验证balance列值为2
    assertThat(projectedResult.getAsObject(BALANCE)).isEqualTo(2); // 验证balance列作为对象的值为2
  }

  @Test // 标记为测试方法
  public void equals_SameResultGiven_WithoutProjections_ShouldReturnTrue() { // 测试方法：相同结果对象且无投影时，equals应返回true
    // Arrange // 准备阶段注释
    ProjectedResult projectedResult = new ProjectedResult(result, Collections.emptyList()); // 创建第一个空的投影结果对象
    ProjectedResult anotherFilterResult = new ProjectedResult(result, Collections.emptyList()); // 创建第二个空的投影结果对象

    // Act // 执行阶段注释
    boolean isEqual = projectedResult.equals(anotherFilterResult); // 比较两个投影结果对象是否相等

    // Assert // 断言阶段注释
    assertThat(isEqual).isTrue(); // 验证两个对象相等
  }

  @Test // 标记为测试方法
  public void equals_DifferentResiltGiven_WithoutProjections_ShouldReturnFalse() { // 测试方法：不同结果对象且无投影时，equals应返回false
    // Arrange // 准备阶段注释
    ProjectedResult projectedResult = new ProjectedResult(result, Collections.emptyList()); // 创建第一个空的投影结果对象
    ProjectedResult anotherFilterResult = // 创建第二个空的投影结果对象，使用空的结果实现
        new ProjectedResult(
            new ResultImpl(Collections.emptyMap(), TABLE_METADATA), Collections.emptyList());

    // Act // 执行阶段注释
    boolean isEqual = projectedResult.equals(anotherFilterResult); // 比较两个投影结果对象是否相等

    // Assert // 断言阶段注释
    assertThat(isEqual).isFalse(); // 验证两个对象不相等
  }

  @Test // 标记为测试方法
  public void equals_SameResultGiven_WithProjections_ShouldReturnTrue() { // 测试方法：相同结果对象且有相同投影时，equals应返回true
    // Arrange // 准备阶段注释
    ProjectedResult projectedResult = // 创建第一个投影结果对象，只投影balance列
        new ProjectedResult(result, Collections.singletonList(BALANCE));
    ProjectedResult anotherFilterResult = // 创建第二个投影结果对象，只投影balance列
        new ProjectedResult(result, Collections.singletonList(BALANCE));

    // Act // 执行阶段注释
    boolean isEqual = projectedResult.equals(anotherFilterResult); // 比较两个投影结果对象是否相等

    // Assert // 断言阶段注释
    assertThat(isEqual).isTrue(); // 验证两个对象相等
  }

  @Test // 标记为测试方法
  public void equals_ResultImplWithSameValuesGiven_WithoutProjections_ShouldReturnTrue() { // 测试方法：投影结果与具有相同值的ResultImpl对象且无投影时，equals应返回true
    // Arrange // 准备阶段注释
    Result projectedResult = new ProjectedResult(result, Collections.emptyList()); // 创建空的投影结果对象
    Result anotherResult = // 创建ResultImpl对象，包含相同的列值
        new ResultImpl(
            ImmutableMap.of( // 使用不可变Map
                ACCOUNT_ID,
                ACCOUNT_ID_COLUMN,
                ACCOUNT_TYPE,
                ACCOUNT_TYPE_COLUMN,
                BALANCE,
                BALANCE_COLUMN),
            TABLE_METADATA);

    // Act // 执行阶段注释
    boolean isEqual = projectedResult.equals(anotherResult); // 比较投影结果和ResultImpl对象是否相等

    // Assert // 断言阶段注释
    assertThat(isEqual).isTrue(); // 验证两个对象相等
  }

  @Test // 标记为测试方法
  public void equals_ResultImplWithSameValuesGiven_WithProjections_ShouldReturnFalse() { // 测试方法：投影结果与ResultImpl对象且投影结果有投影时，equals应返回false（因为ResultImpl没有投影概念）
    // Arrange // 准备阶段注释
    Result projectedResult = new ProjectedResult(result, Collections.singletonList(BALANCE)); // 创建投影结果对象，只投影balance列

    // Act // 执行阶段注释
    boolean isEqual = projectedResult.equals(result); // 比较投影结果和原始ResultImpl对象是否相等

    // Assert // 断言阶段注释
    assertThat(isEqual).isFalse(); // 验证两个对象不相等（因为投影结果只包含部分列）
  }

  @Test // 标记为测试方法
  public void equals_ResultImplWithDifferentValuesGiven_WithSameProjections_ShouldReturnTrue() { // 测试方法：投影结果与只包含投影列的ResultImpl对象时，equals应返回true
    // Arrange // 准备阶段注释
    Result projectedResult = new ProjectedResult(result, Collections.singletonList(BALANCE)); // 创建投影结果对象，只投影balance列
    Result anotherResult = new ResultImpl(ImmutableMap.of(BALANCE, BALANCE_COLUMN), TABLE_METADATA); // 创建ResultImpl对象，只包含balance列

    // Act // 执行阶段注释
    boolean isEqual = projectedResult.equals(anotherResult); // 比较投影结果和ResultImpl对象是否相等

    // Assert // 断言阶段注释
    assertThat(isEqual).isTrue(); // 验证两个对象相等（因为包含的列和值相同）
  }
}
