package com.scalar.db.storage.cosmos;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.scalar.db.common.TableMetadataManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class StatementHandlerTest { // Cosmos存储层StatementHandler测试类，用于验证SelectStatementHandler的构造函数参数校验逻辑

  private static final int FETCH_SIZE = 10; // 定义每次查询获取的记录数常量，用于模拟分页查询的批次大小

  @Mock private TableMetadataManager metadataManager; // Mock的表元数据管理器，用于模拟获取表结构信息

  @BeforeEach
  public void setUp() throws Exception { // 每个测试方法执行前的初始化方法，用于初始化Mock对象
    MockitoAnnotations.openMocks(this).close(); // 初始化当前测试类中的所有Mock注解字段，并立即关闭以释放资源
  }

  @Test
  public void constructor_NullGiven_ShouldThrowNullPointerException() { // 测试方法：验证当向SelectStatementHandler构造函数传入null参数时，应抛出NullPointerException异常
    // Act Assert
    assertThatThrownBy(() -> new SelectStatementHandler(null, metadataManager, FETCH_SIZE)) // 使用AssertJ断言库验证：当调用SelectStatementHandler构造函数并传入null作为第一个参数时，应该抛出异常
        .isInstanceOf(NullPointerException.class); // 断言抛出的异常类型为NullPointerException，确保参数校验逻辑正确工作
  }
}
