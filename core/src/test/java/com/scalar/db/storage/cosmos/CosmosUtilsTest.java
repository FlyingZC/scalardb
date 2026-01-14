package com.scalar.db.storage.cosmos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.azure.cosmos.ConsistencyLevel;
import java.util.Optional;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class CosmosUtilsTest { // CosmosUtils工具类的单元测试类，用于测试CosmosDB一致性级别获取等工具方法的正确性

  @Mock private CosmosConfig cosmosConfig; // 使用Mockito创建的CosmosConfig模拟对象，用于测试配置相关逻辑

  @BeforeEach
  public void setUp() throws Exception { // 每个测试方法执行前的初始化方法，用于设置测试环境
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解，创建并注入mock对象
  }

  @Test
  public void getConsistencyLevel_ShouldReturnStrongConsistency() { // 测试方法：验证当未配置一致性级别时，应返回默认的STRONG强一致性级别
    // Arrange

    // Act
    ConsistencyLevel actual = CosmosUtils.getConsistencyLevel(cosmosConfig); // 调用CosmosUtils的getConsistencyLevel方法获取实际的一致性级别

    // Assert
    assertThat(actual).isEqualTo(ConsistencyLevel.STRONG); // 断言返回的一致性级别为STRONG强一致性
  }

  @Test
  public void getConsistencyLevel_StrongGiven_ShouldReturnStrongConsistency() { // 测试方法：验证当配置为STRONG时，应正确返回STRONG强一致性级别
    // Arrange
    when(cosmosConfig.getConsistencyLevel()).thenReturn(Optional.of("STRONG")); // 模拟cosmosConfig.getConsistencyLevel()返回包含"STRONG"的Optional

    // Act
    ConsistencyLevel actual = CosmosUtils.getConsistencyLevel(cosmosConfig); // 调用CosmosUtils的getConsistencyLevel方法获取实际的一致性级别

    // Assert
    assertThat(actual).isEqualTo(ConsistencyLevel.STRONG); // 断言返回的一致性级别为STRONG强一致性
  }

  @Test
  public void getConsistencyLevel_BoundedStalenessGiven_ShouldReturnBoundedStalenessConsistency() { // 测试方法：验证当配置为bounded_staleness时，应正确返回BOUNDED_STALENESS有限过期一致性级别
    // Arrange
    when(cosmosConfig.getConsistencyLevel()).thenReturn(Optional.of("bounded_staleness")); // 模拟cosmosConfig.getConsistencyLevel()返回包含"bounded_staleness"的Optional

    // Act
    ConsistencyLevel actual = CosmosUtils.getConsistencyLevel(cosmosConfig); // 调用CosmosUtils的getConsistencyLevel方法获取实际的一致性级别

    // Assert
    assertThat(actual).isEqualTo(ConsistencyLevel.BOUNDED_STALENESS); // 断言返回的一致性级别为BOUNDED_STALENESS有限过期一致性
  }

  @Test
  public void getConsistencyLevel_InvalidConsistencyGiven_ShouldThrowIllegalArgumentException() { // 测试方法：验证当传入无效的一致性级别字符串时，应抛出IllegalArgumentException异常
    // Arrange
    when(cosmosConfig.getConsistencyLevel()).thenReturn(Optional.of("any")); // 模拟cosmosConfig.getConsistencyLevel()返回包含无效值"any"的Optional

    // Act Assert
    Assertions.assertThatThrownBy(() -> CosmosUtils.getConsistencyLevel(cosmosConfig)) // 使用AssertJ的断言方法验证抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型为IllegalArgumentException
  }
}
