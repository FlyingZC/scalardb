package com.scalar.db.common; // 定义测试类所属的包路径，位于common公共模块下

import static org.assertj.core.api.Assertions.assertThat; // 导入断言库，用于验证测试结果
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入断言库，用于验证异常抛出
import static org.mockito.ArgumentMatchers.anyString; // 导入Mockito参数匹配器，用于匹配任意字符串参数
import static org.mockito.Mockito.mock; // 导入Mockito的mock方法，用于创建模拟对象
import static org.mockito.Mockito.times; // 导入Mockito的times方法，用于验证方法调用次数
import static org.mockito.Mockito.verify; // 导入Mockito的verify方法，用于验证方法调用
import static org.mockito.Mockito.when; // 导入Mockito的when方法，用于设置模拟对象的行为

import com.scalar.db.api.DistributedStorageAdmin; // 导入分布式存储管理接口，用于管理存储元数据
import com.scalar.db.api.Get; // 导入Get操作类，用于获取数据
import com.scalar.db.api.Operation; // 导入操作接口，表示数据库操作的基类
import com.scalar.db.api.VirtualTableInfo; // 导入虚拟表信息接口，描述虚拟表的元数据
import com.scalar.db.api.VirtualTableJoinType; // 导入虚拟表连接类型枚举，定义连接方式
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常，表示存储操作失败
import com.scalar.db.io.Key; // 导入Key类，用于表示数据库键
import java.util.Optional; // 导入Optional类，用于包装可能为空的值
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，在每个测试方法前执行
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于自动创建模拟对象
import org.mockito.MockitoAnnotations; // 导入MockitoAnnotations类，用于初始化Mockito注解

public class VirtualTableInfoManagerTest { // 测试类：VirtualTableInfoManager的单元测试，验证虚拟表信息管理器的缓存、异常处理和查询功能

  @Mock private DistributedStorageAdmin admin; // 模拟的分布式存储管理对象，用于测试时模拟底层存储操作

  private VirtualTableInfoManager manager; // 被测试的虚拟表信息管理器实例，负责管理虚拟表信息的缓存和查询

  @BeforeEach // 在每个测试方法执行前初始化测试环境
  public void setUp() throws Exception { // 测试设置方法，初始化Mock对象和测试环境
    MockitoAnnotations.openMocks(this).close(); // 初始化Mock注解，自动创建并注入@Mock标记的对象
  }

  @Test // 测试方法标记
  public void getVirtualTableInfo_WithOperation_VirtualTableExists_ShouldReturnVirtualTableInfo() // 测试场景：通过Operation对象获取虚拟表信息，虚拟表存在时应返回正确的信息
      throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段：设置测试数据和模拟对象行为
    manager = new VirtualTableInfoManager(admin, -1); // 创建虚拟表信息管理器，设置缓存过期时间为-1表示永不过期
    VirtualTableInfo virtualTableInfo = createVirtualTableInfo(); // 创建模拟的虚拟表信息对象
    when(admin.getVirtualTableInfo("ns", "table")).thenReturn(Optional.of(virtualTableInfo)); // 模拟admin返回虚拟表信息

    Operation operation = // 创建Get操作对象，指定命名空间和表名
        Get.newBuilder().namespace("ns").table("table").partitionKey(Key.ofInt("pk", 1)).build(); // 构建完整的Get操作，包含分区键

    // Act // 执行阶段：调用被测试的方法
    VirtualTableInfo result = manager.getVirtualTableInfo(operation); // 通过操作对象获取虚拟表信息

    // Assert // 验证阶段：验证结果是否符合预期
    assertThat(result).isNotNull(); // 验证返回结果不为空
    assertThat(result.getNamespaceName()).isEqualTo("ns"); // 验证命名空间名称正确
    assertThat(result.getTableName()).isEqualTo("table"); // 验证表名正确
    verify(admin).getVirtualTableInfo("ns", "table"); // 验证admin的getVirtualTableInfo方法被调用了一次
  }

  @Test // 测试方法标记
  public void getVirtualTableInfo_WithOperation_OperationDoesNotHaveNamespace_ShouldThrowException() // 测试场景：操作对象缺少命名空间时应抛出异常
      throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段：设置测试数据和模拟对象行为
    manager = new VirtualTableInfoManager(admin, -1); // 创建虚拟表信息管理器
    Operation operation = mock(Operation.class); // 创建模拟的操作对象
    when(operation.forNamespace()).thenReturn(Optional.empty()); // 模拟操作对象没有命名空间
    when(operation.forTable()).thenReturn(Optional.of("table")); // 模拟操作对象有表名

    // Act Assert // 执行并验证阶段：验证抛出正确的异常
    assertThatThrownBy(() -> manager.getVirtualTableInfo(operation)) // 验证调用方法时抛出异常
        .isInstanceOf(IllegalArgumentException.class) // 验证异常类型为非法参数异常
        .hasMessageContaining("does not have"); // 验证异常消息包含特定文本
  }

  @Test // 测试方法标记
  public void getVirtualTableInfo_WithOperation_OperationDoesNotHaveTable_ShouldThrowException() // 测试场景：操作对象缺少表名时应抛出异常
      throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段：设置测试数据和模拟对象行为
    manager = new VirtualTableInfoManager(admin, -1); // 创建虚拟表信息管理器
    Operation operation = mock(Operation.class); // 创建模拟的操作对象
    when(operation.forNamespace()).thenReturn(Optional.of("ns")); // 模拟操作对象有命名空间
    when(operation.forTable()).thenReturn(Optional.empty()); // 模拟操作对象没有表名

    // Act Assert // 执行并验证阶段：验证抛出正确的异常
    assertThatThrownBy(() -> manager.getVirtualTableInfo(operation)) // 验证调用方法时抛出异常
        .isInstanceOf(IllegalArgumentException.class) // 验证异常类型为非法参数异常
        .hasMessageContaining("does not have"); // 验证异常消息包含特定文本
  }

  @Test // 测试方法标记
  public void getVirtualTableInfo_VirtualTableExists_ShouldReturnVirtualTableInfo() // 测试场景：虚拟表存在时应返回正确的虚拟表信息
      throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段：设置测试数据和模拟对象行为
    manager = new VirtualTableInfoManager(admin, -1); // 创建虚拟表信息管理器，缓存永不过期
    VirtualTableInfo virtualTableInfo = createVirtualTableInfo(); // 创建模拟的虚拟表信息对象
    when(admin.getVirtualTableInfo("ns", "table")).thenReturn(Optional.of(virtualTableInfo)); // 模拟admin返回虚拟表信息

    // Act // 执行阶段：调用被测试的方法
    VirtualTableInfo result = manager.getVirtualTableInfo("ns", "table"); // 通过命名空间和表名获取虚拟表信息

    // Assert // 验证阶段：验证结果是否符合预期
    assertThat(result).isNotNull(); // 验证返回结果不为空
    assertThat(result.getNamespaceName()).isEqualTo("ns"); // 验证命名空间名称正确
    assertThat(result.getTableName()).isEqualTo("table"); // 验证表名正确
    assertThat(result.getLeftSourceNamespaceName()).isEqualTo("left_ns"); // 验证左源命名空间名称正确
    assertThat(result.getLeftSourceTableName()).isEqualTo("left_table"); // 验证左源表名正确
    assertThat(result.getRightSourceNamespaceName()).isEqualTo("right_ns"); // 验证右源命名空间名称正确
    assertThat(result.getRightSourceTableName()).isEqualTo("right_table"); // 验证右源表名正确
    assertThat(result.getJoinType()).isEqualTo(VirtualTableJoinType.INNER); // 验证连接类型为内连接
    verify(admin).getVirtualTableInfo("ns", "table"); // 验证admin的getVirtualTableInfo方法被调用了一次
  }

  @Test // 测试方法标记
  public void getVirtualTableInfo_VirtualTableDoesNotExist_ShouldReturnNull() throws Exception { // 测试场景：虚拟表不存在时应返回null
    // Arrange // 准备阶段：设置测试数据和模拟对象行为
    manager = new VirtualTableInfoManager(admin, -1); // 创建虚拟表信息管理器
    when(admin.getVirtualTableInfo("ns", "table")).thenReturn(Optional.empty()); // 模拟admin返回空的Optional，表示虚拟表不存在

    // Act // 执行阶段：调用被测试的方法
    VirtualTableInfo result = manager.getVirtualTableInfo("ns", "table"); // 获取虚拟表信息

    // Assert // 验证阶段：验证结果是否符合预期
    assertThat(result).isNull(); // 验证返回结果为null
    verify(admin).getVirtualTableInfo("ns", "table"); // 验证admin的getVirtualTableInfo方法被调用了一次
  }

  @Test // 测试方法标记
  public void getVirtualTableInfo_CalledMultipleTimes_ShouldUseCache() throws Exception { // 测试场景：多次调用时应使用缓存，避免重复查询存储
    // Arrange // 准备阶段：设置测试数据和模拟对象行为
    manager = new VirtualTableInfoManager(admin, -1); // 创建虚拟表信息管理器，缓存永不过期
    VirtualTableInfo virtualTableInfo = createVirtualTableInfo(); // 创建模拟的虚拟表信息对象
    when(admin.getVirtualTableInfo("ns", "table")).thenReturn(Optional.of(virtualTableInfo)); // 模拟admin返回虚拟表信息

    // Act // 执行阶段：多次调用被测试的方法
    VirtualTableInfo result1 = manager.getVirtualTableInfo("ns", "table"); // 第一次调用
    VirtualTableInfo result2 = manager.getVirtualTableInfo("ns", "table"); // 第二次调用
    VirtualTableInfo result3 = manager.getVirtualTableInfo("ns", "table"); // 第三次调用

    // Assert // 验证阶段：验证缓存机制是否生效
    assertThat(result1).isNotNull(); // 验证第一次调用结果不为空
    assertThat(result2).isNotNull(); // 验证第二次调用结果不为空
    assertThat(result3).isNotNull(); // 验证第三次调用结果不为空
    verify(admin, times(1)).getVirtualTableInfo("ns", "table"); // 验证admin的getVirtualTableInfo方法只被调用了一次，说明后续调用使用了缓存
  }

  @Test // 测试方法标记
  public void getVirtualTableInfo_WithCacheExpiration_ShouldExpireCache() throws Exception { // 测试场景：缓存过期后应重新查询存储
    // Arrange // 准备阶段：设置测试数据和模拟对象行为
    manager = new VirtualTableInfoManager(admin, 1); // 创建虚拟表信息管理器，设置缓存过期时间为1秒
    VirtualTableInfo virtualTableInfo = createVirtualTableInfo(); // 创建模拟的虚拟表信息对象
    when(admin.getVirtualTableInfo(anyString(), anyString())) // 模拟admin返回虚拟表信息，使用任意字符串匹配
        .thenReturn(Optional.of(virtualTableInfo)); // 返回虚拟表信息

    // Act // 执行阶段：测试缓存过期机制
    manager.getVirtualTableInfo("ns", "table"); // 第一次调用，会查询存储并缓存结果
    Thread.sleep(1100); // 等待1100毫秒，确保缓存过期
    manager.getVirtualTableInfo("ns", "table"); // 第二次调用，缓存已过期，会重新查询存储

    // Assert // 验证阶段：验证缓存过期后是否重新查询
    verify(admin, times(2)).getVirtualTableInfo("ns", "table"); // 验证admin的getVirtualTableInfo方法被调用了两次，说明缓存过期后重新查询
  }

  @Test // 测试方法标记
  public void getVirtualTableInfo_VirtualTableDoesNotExist_ShouldCacheEmptyResult() // 测试场景：虚拟表不存在时应缓存空结果，避免重复查询
      throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段：设置测试数据和模拟对象行为
    manager = new VirtualTableInfoManager(admin, -1); // 创建虚拟表信息管理器，缓存永不过期
    when(admin.getVirtualTableInfo("ns", "table")).thenReturn(Optional.empty()); // 模拟admin返回空的Optional，表示虚拟表不存在

    // Act // 执行阶段：多次调用被测试的方法
    manager.getVirtualTableInfo("ns", "table"); // 第一次调用
    manager.getVirtualTableInfo("ns", "table"); // 第二次调用
    manager.getVirtualTableInfo("ns", "table"); // 第三次调用

    // Assert // 验证阶段：验证空结果是否被缓存
    verify(admin, times(1)).getVirtualTableInfo("ns", "table"); // 验证admin的getVirtualTableInfo方法只被调用了一次，说明Optional.empty()也被缓存了
  }

  @Test // 测试方法标记
  public void getVirtualTableInfo_AdminThrowsRuntimeException_ShouldThrowRuntimeException() // 测试场景：admin抛出运行时异常时应直接抛出
      throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段：设置测试数据和模拟对象行为
    manager = new VirtualTableInfoManager(admin, -1); // 创建虚拟表信息管理器
    when(admin.getVirtualTableInfo("ns", "table")) // 模拟admin抛出非法参数异常
        .thenThrow(new IllegalArgumentException("Table does not exist")); // 抛出异常，模拟表不存在的情况

    // Act Assert // 执行并验证阶段：验证异常是否正确抛出
    assertThatThrownBy(() -> manager.getVirtualTableInfo("ns", "table")) // 验证调用方法时抛出异常
        .isInstanceOf(IllegalArgumentException.class) // 验证异常类型为非法参数异常
        .hasMessageContaining("Table does not exist"); // 验证异常消息包含特定文本
  }

  @Test // 测试方法标记
  public void getVirtualTableInfo_AdminThrowsExecutionException_ShouldWrapInExecutionException() // 测试场景：admin抛出ExecutionException时应包装并抛出
      throws Exception { // 声明可能抛出异常
    // Arrange // 准备阶段：设置测试数据和模拟对象行为
    manager = new VirtualTableInfoManager(admin, -1); // 创建虚拟表信息管理器
    when(admin.getVirtualTableInfo("ns", "table")) // 模拟admin抛出执行异常
        .thenThrow(new ExecutionException("Storage execution error")); // 抛出存储执行异常

    // Act Assert // 执行并验证阶段：验证异常是否正确包装和抛出
    assertThatThrownBy(() -> manager.getVirtualTableInfo("ns", "table")) // 验证调用方法时抛出异常
        .isInstanceOf(ExecutionException.class) // 验证异常类型为执行异常
        .hasMessageContaining("Getting the virtual table information failed") // 验证异常消息包含获取失败的描述
        .hasMessageContaining("ns.table"); // 验证异常消息包含表标识符
  }

  private VirtualTableInfo createVirtualTableInfo() { // 辅助方法：创建一个模拟的虚拟表信息对象，用于测试
    return new VirtualTableInfo() { // 返回VirtualTableInfo的匿名实现类
      @Override // 重写接口方法
      public String getNamespaceName() { // 获取虚拟表的命名空间名称
        return "ns"; // 返回命名空间名称
      }

      @Override // 重写接口方法
      public String getTableName() { // 获取虚拟表的表名
        return "table"; // 返回表名
      }

      @Override // 重写接口方法
      public String getLeftSourceNamespaceName() { // 获取虚拟表左源表的命名空间名称
        return "left_ns"; // 返回左源命名空间名称
      }

      @Override // 重写接口方法
      public String getLeftSourceTableName() { // 获取虚拟表左源表的表名
        return "left_table"; // 返回左源表名
      }

      @Override // 重写接口方法
      public String getRightSourceNamespaceName() { // 获取虚拟表右源表的命名空间名称
        return "right_ns"; // 返回右源命名空间名称
      }

      @Override // 重写接口方法
      public String getRightSourceTableName() { // 获取虚拟表右源表的表名
        return "right_table"; // 返回右源表名
      }

      @Override // 重写接口方法
      public VirtualTableJoinType getJoinType() { // 获取虚拟表的连接类型
        return VirtualTableJoinType.INNER; // 返回内连接类型
      }
    };
  }
}