package com.scalar.db.transaction.consensuscommit;

import static org.assertj.core.api.Assertions.assertThat;

import com.scalar.db.api.Put;
import com.scalar.db.io.Key;
import org.junit.jupiter.api.Test;

public class ConsensusCommitOperationAttributesTest { // ConsensusCommit操作属性测试类，用于验证ConsensusCommit协议中操作属性（如隐式预读、插入模式）的启用、禁用和查询功能是否正常工作

  @Test
  public void enableImplicitPreRead_PutGiven_ShouldReturnPutWithImplicitPreReadEnabled() { // 测试方法：验证对Put操作启用隐式预读属性后，返回的Put对象是否正确设置了该属性
    // Arrange // 准备阶段：创建一个基础的Put操作对象，指定命名空间、表名和分区键
    Put put =
        Put.newBuilder().namespace("ns").table("table").partitionKey(Key.ofInt("p", 0)).build();

    // Act // 执行阶段：调用enableImplicitPreRead方法，为Put操作启用隐式预读属性
    Put result = ConsensusCommitOperationAttributes.enableImplicitPreRead(put);

    // Assert // 断言阶段：验证返回的Put对象中是否包含隐式预读属性，并且属性值为"true"
    assertThat(result.getAttribute(ConsensusCommitOperationAttributes.IMPLICIT_PRE_READ_ENABLED))
        .hasValue("true");
  }

  @Test
  public void enableImplicitPreRead_MapGiven_ShouldAddImplicitPreReadEnabledToAttributes() { // 测试方法：验证对Map属性集合启用隐式预读属性后，是否正确添加了该属性键值对
    // Arrange // 准备阶段：创建一个空的HashMap用于存储操作属性
    java.util.Map<String, String> attributes = new java.util.HashMap<>();

    // Act // 执行阶段：调用enableImplicitPreRead方法，向Map中添加隐式预读属性
    ConsensusCommitOperationAttributes.enableImplicitPreRead(attributes);

    // Assert // 断言阶段：验证Map中是否包含了隐式预读属性，并且属性值为"true"
    assertThat(attributes)
        .containsEntry(ConsensusCommitOperationAttributes.IMPLICIT_PRE_READ_ENABLED, "true");
  }

  @Test
  public void disableImplicitPreRead_PutGiven_ShouldReturnPutWithImplicitPreReadDisabled() { // 测试方法：验证对已启用隐式预读的Put操作禁用该属性后，返回的Put对象是否正确移除了该属性
    // Arrange // 准备阶段：创建一个已启用隐式预读属性的Put操作对象
    Put put =
        Put.newBuilder()
            .namespace("ns")
            .table("table")
            .partitionKey(Key.ofInt("p", 0))
            .enableImplicitPreRead()
            .build();

    // Act // 执行阶段：调用disableImplicitPreRead方法，禁用Put操作的隐式预读属性
    Put result = ConsensusCommitOperationAttributes.disableImplicitPreRead(put);

    // Assert // 断言阶段：验证返回的Put对象中是否不再包含隐式预读属性
    assertThat(result.getAttribute(ConsensusCommitOperationAttributes.IMPLICIT_PRE_READ_ENABLED))
        .isEmpty();
  }

  @Test
  public void disableImplicitPreRead_MapGiven_ShouldRemoveImplicitPreReadEnabledFromAttributes() { // 测试方法：验证对包含隐式预读属性的Map集合禁用该属性后，是否正确移除了该属性键值对
    // Arrange // 准备阶段：创建一个包含隐式预读属性的HashMap
    java.util.Map<String, String> attributes = new java.util.HashMap<>();
    attributes.put(ConsensusCommitOperationAttributes.IMPLICIT_PRE_READ_ENABLED, "true");

    // Act // 执行阶段：调用disableImplicitPreRead方法，从Map中移除隐式预读属性
    ConsensusCommitOperationAttributes.disableImplicitPreRead(attributes);

    // Assert // 断言阶段：验证Map中是否不再包含隐式预读属性的键
    assertThat(attributes)
        .doesNotContainKey(ConsensusCommitOperationAttributes.IMPLICIT_PRE_READ_ENABLED);
  }

  @Test
  public void enableInsertMode_PutGiven_ShouldReturnPutWithInsertModeEnabled() { // 测试方法：验证对Put操作启用插入模式属性后，返回的Put对象是否正确设置了该属性
    // Arrange // 准备阶段：创建一个基础的Put操作对象，指定命名空间、表名和分区键
    Put put =
        Put.newBuilder().namespace("ns").table("table").partitionKey(Key.ofInt("p", 0)).build();

    // Act // 执行阶段：调用enableInsertMode方法，为Put操作启用插入模式属性
    Put result = ConsensusCommitOperationAttributes.enableInsertMode(put);

    // Assert // 断言阶段：验证返回的Put对象中是否包含插入模式属性，并且属性值为"true"
    assertThat(result.getAttribute(ConsensusCommitOperationAttributes.INSERT_MODE_ENABLED))
        .hasValue("true");
  }

  @Test
  public void enableInsertMode_MapGiven_ShouldAddInsertModeEnabledToAttributes() { // 测试方法：验证对Map属性集合启用插入模式属性后，是否正确添加了该属性键值对
    // Arrange // 准备阶段：创建一个空的HashMap用于存储操作属性
    java.util.Map<String, String> attributes = new java.util.HashMap<>();

    // Act // 执行阶段：调用enableInsertMode方法，向Map中添加插入模式属性
    ConsensusCommitOperationAttributes.enableInsertMode(attributes);

    // Assert // 断言阶段：验证Map中是否包含了插入模式属性，并且属性值为"true"
    assertThat(attributes)
        .containsEntry(ConsensusCommitOperationAttributes.INSERT_MODE_ENABLED, "true");
  }

  @Test
  public void disableInsertMode_PutGiven_ShouldReturnPutWithInsertModeDisabled() { // 测试方法：验证对已启用插入模式的Put操作禁用该属性后，返回的Put对象是否正确移除了该属性
    // Arrange // 准备阶段：创建一个已启用插入模式属性的Put操作对象
    Put put =
        Put.newBuilder()
            .namespace("ns")
            .table("table")
            .partitionKey(Key.ofInt("p", 0))
            .enableInsertMode()
            .build();

    // Act // 执行阶段：调用disableInsertMode方法，禁用Put操作的插入模式属性
    Put result = ConsensusCommitOperationAttributes.disableInsertMode(put);

    // Assert // 断言阶段：验证返回的Put对象中是否不再包含插入模式属性
    assertThat(result.getAttribute(ConsensusCommitOperationAttributes.INSERT_MODE_ENABLED))
        .isEmpty();
  }

  @Test
  public void disableInsertMode_MapGiven_ShouldRemoveInsertModeEnabledFromAttributes() { // 测试方法：验证对包含插入模式属性的Map集合禁用该属性后，是否正确移除了该属性键值对
    // Arrange // 准备阶段：创建一个包含插入模式属性的HashMap
    java.util.Map<String, String> attributes = new java.util.HashMap<>();
    attributes.put(ConsensusCommitOperationAttributes.INSERT_MODE_ENABLED, "true");

    // Act // 执行阶段：调用disableInsertMode方法，从Map中移除插入模式属性
    ConsensusCommitOperationAttributes.disableInsertMode(attributes);

    // Assert // 断言阶段：验证Map中是否不再包含插入模式属性的键
    assertThat(attributes)
        .doesNotContainKey(ConsensusCommitOperationAttributes.INSERT_MODE_ENABLED);
  }

  @Test
  public void isImplicitPreReadEnabled_PutWithImplicitPreReadEnabledGiven_ShouldReturnTrue() { // 测试方法：验证查询已启用隐式预读的Put操作时，是否返回true
    // Arrange // 准备阶段：创建一个已启用隐式预读属性的Put操作对象
    Put put =
        Put.newBuilder()
            .namespace("ns")
            .table("table")
            .partitionKey(Key.ofInt("p", 0))
            .enableImplicitPreRead()
            .build();

    // Act // 执行阶段：调用isImplicitPreReadEnabled方法，查询Put操作是否启用了隐式预读
    boolean result = ConsensusCommitOperationAttributes.isImplicitPreReadEnabled(put);

    // Assert // 断言阶段：验证返回结果是否为true
    assertThat(result).isTrue();
  }

  @Test
  public void isImplicitPreReadEnabled_PutWithImplicitPreReadDisabledGiven_ShouldReturnFalse() { // 测试方法：验证查询未启用隐式预读的Put操作时，是否返回false
    // Arrange // 准备阶段：创建一个未启用隐式预读属性的Put操作对象
    Put put =
        Put.newBuilder().namespace("ns").table("table").partitionKey(Key.ofInt("p", 0)).build();

    // Act // 执行阶段：调用isImplicitPreReadEnabled方法，查询Put操作是否启用了隐式预读
    boolean result = ConsensusCommitOperationAttributes.isImplicitPreReadEnabled(put);

    // Assert // 断言阶段：验证返回结果是否为false
    assertThat(result).isFalse();
  }

  @Test
  public void isInsertModeEnabled_PutWithInsertModeEnabledGiven_ShouldReturnTrue() { // 测试方法：验证查询已启用插入模式的Put操作时，是否返回true
    // Arrange // 准备阶段：创建一个已启用插入模式属性的Put操作对象
    Put put =
        Put.newBuilder()
            .namespace("ns")
            .table("table")
            .partitionKey(Key.ofInt("p", 0))
            .enableInsertMode()
            .build();

    // Act // 执行阶段：调用isInsertModeEnabled方法，查询Put操作是否启用了插入模式
    boolean result = ConsensusCommitOperationAttributes.isInsertModeEnabled(put);

    // Assert // 断言阶段：验证返回结果是否为true
    assertThat(result).isTrue();
  }

  @Test
  public void isInsertModeEnabled_PutWithInsertModeDisabledGiven_ShouldReturnFalse() { // 测试方法：验证查询未启用插入模式的Put操作时，是否返回false
    // Arrange // 准备阶段：创建一个未启用插入模式属性的Put操作对象
    Put put =
        Put.newBuilder().namespace("ns").table("table").partitionKey(Key.ofInt("p", 0)).build();

    // Act // 执行阶段：调用isInsertModeEnabled方法，查询Put操作是否启用了插入模式
    boolean result = ConsensusCommitOperationAttributes.isInsertModeEnabled(put);

    // Assert // 断言阶段：验证返回结果是否为false
    assertThat(result).isFalse();
  }
}