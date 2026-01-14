package com.scalar.db.transaction.consensuscommit; // package声明：指定该测试类所属的包，位于consensuscommit事务模块中

import static org.assertj.core.api.Assertions.assertThat; // 静态导入：使用AssertJ断言库的assertThat方法
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 静态导入：使用AssertJ断言库的异常断言方法
import static org.mockito.ArgumentMatchers.anyString; // 静态导入：Mockito的参数匹配器，用于匹配任意字符串参数
import static org.mockito.Mockito.mock; // 静态导入：Mockito的mock方法，用于创建模拟对象
import static org.mockito.Mockito.times; // 静态导入：Mockito的times验证方法，用于验证调用次数
import static org.mockito.Mockito.verify; // 静态导入：Mockito的verify方法，用于验证方法调用
import static org.mockito.Mockito.when; // 静态导入：Mockito的when方法，用于设置模拟对象的行为

import com.google.common.util.concurrent.Uninterruptibles; // 导入Guava工具类：提供不可中断的线程休眠方法
import com.scalar.db.api.DistributedStorageAdmin; // 导入分布式存储管理接口：用于管理分布式存储的元数据
import com.scalar.db.api.Get; // 导入Get操作类：用于构建和执行获取操作
import com.scalar.db.api.Scan.Ordering.Order; // 导入排序枚举：定义扫描结果的排序方向（升序/降序）
import com.scalar.db.api.TableMetadata; // 导入表元数据类：描述表的schema信息
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常：表示存储操作执行失败
import com.scalar.db.io.DataType; // 导入数据类型枚举：定义支持的数据类型
import com.scalar.db.io.Key; // 导入Key类：用于构建分区键和聚类键
import java.util.Arrays; // 导入Arrays工具类：提供数组操作方法
import java.util.Collections; // 导入Collections工具类：提供集合操作方法
import java.util.HashSet; // 导入HashSet类：无序不重复的集合实现
import java.util.LinkedHashSet; // 导入LinkedHashSet类：有序不重复的集合实现，保持插入顺序
import java.util.concurrent.TimeUnit; // 导入时间单位枚举：用于时间相关操作
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5注解：在每个测试方法执行前运行初始化方法
import org.junit.jupiter.api.Test; // 导入JUnit5注解：标记测试方法
import org.mockito.Mock; // 导入Mockito注解：用于创建模拟对象
import org.mockito.MockitoAnnotations; // 导入Mockito工具类：用于初始化Mockito注解

public class TransactionTableMetadataManagerTest { // 测试类：TransactionTableMetadataManager的单元测试类，验证事务表元数据管理器的缓存和获取逻辑

  private static final String ACCOUNT_ID = "account_id"; // 常量：账户ID列名，用于测试数据
  private static final String ACCOUNT_TYPE = "account_type"; // 常量：账户类型列名，用于测试数据
  private static final String BALANCE = "balance"; // 常量：余额列名，用于测试数据
  private static final String BRANCH = "branch"; // 常量：分行列名，用于测试数据

  @Mock private DistributedStorageAdmin admin; // 模拟对象：分布式存储管理器，用于模拟元数据获取操作
  private TableMetadata tableMetadata; // 成员变量：表元数据对象，存储测试用的表结构信息

  @BeforeEach // JUnit5注解：在每个测试方法执行前运行此方法
  public void setUp() throws Exception { // 测试初始化方法：设置测试环境，初始化模拟对象和测试数据
    MockitoAnnotations.openMocks(this).close(); // 初始化Mockito注解，创建@Mock标注的模拟对象

    // Arrange // 测试准备阶段：构建测试数据
    tableMetadata = // 创建表元数据对象，包含业务列和事务元数据列
        TableMetadata.newBuilder() // 使用构建器模式创建TableMetadata实例
            .addColumn(ACCOUNT_ID, DataType.INT) // 添加账户ID列，数据类型为整数
            .addColumn(ACCOUNT_TYPE, DataType.INT) // 添加账户类型列，数据类型为整数
            .addColumn(BALANCE, DataType.INT) // 添加余额列，数据类型为整数
            .addColumn(BRANCH, DataType.TEXT) // 添加分行列，数据类型为文本
            .addColumn(Attribute.ID, DataType.TEXT) // 添加事务ID列，用于标识事务
            .addColumn(Attribute.STATE, DataType.INT) // 添加事务状态列，表示事务当前状态
            .addColumn(Attribute.VERSION, DataType.INT) // 添加版本列，用于乐观并发控制
            .addColumn(Attribute.PREPARED_AT, DataType.BIGINT) // 添加准备时间戳列，记录事务准备阶段的时间
            .addColumn(Attribute.COMMITTED_AT, DataType.BIGINT) // 添加提交时间戳列，记录事务提交的时间
            .addColumn(Attribute.BEFORE_PREFIX + BALANCE, DataType.INT) // 添加余额的before image列，用于存储修改前的值
            .addColumn(Attribute.BEFORE_PREFIX + BRANCH, DataType.TEXT) // 添加分行的before image列，用于存储修改前的值
            .addColumn(Attribute.BEFORE_ID, DataType.TEXT) // 添加before image的事务ID列
            .addColumn(Attribute.BEFORE_STATE, DataType.INT) // 添加before image的事务状态列
            .addColumn(Attribute.BEFORE_VERSION, DataType.INT) // 添加before image的版本列
            .addColumn(Attribute.BEFORE_PREPARED_AT, DataType.BIGINT) // 添加before image的准备时间戳列
            .addColumn(Attribute.BEFORE_COMMITTED_AT, DataType.BIGINT) // 添加before image的提交时间戳列
            .addPartitionKey(ACCOUNT_ID) // 设置账户ID为分区键，用于数据分片
            .addClusteringKey(ACCOUNT_TYPE) // 设置账户类型为聚类键，用于分区内排序
            .addSecondaryIndex(BRANCH) // 添加分行的二级索引，支持按分行查询
            .build(); // 构建TableMetadata对象
    when(admin.getTableMetadata(anyString(), anyString())).thenReturn(tableMetadata); // 设置模拟行为：当调用getTableMetadata时返回预设的tableMetadata
  }

  @Test // JUnit5注解：标记此方法为测试方法
  public void getTransactionTableMetadata_CalledOnce_ShouldCallDistributedStorageAdminOnce() // 测试方法：验证首次调用getTransactionTableMetadata时，只调用一次DistributedStorageAdmin
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 测试准备阶段：创建TransactionTableMetadataManager实例
    TransactionTableMetadataManager tableMetadataManager = // 创建事务表元数据管理器实例，缓存过期时间设为-1表示永不过期
        new TransactionTableMetadataManager(admin, -1); // 传入模拟的admin和缓存过期时间

    // Act // 测试执行阶段：调用getTransactionTableMetadata方法
    TransactionTableMetadata actual = // 获取事务表元数据
        tableMetadataManager.getTransactionTableMetadata( // 调用管理器的获取方法
            Get.newBuilder() // 使用构建器创建Get操作
                .namespace("ns") // 设置命名空间为"ns"
                .table("tbl") // 设置表名为"tbl"
                .partitionKey(Key.ofText("c1", "aaa")) // 设置分区键
                .build()); // 构建Get对象

    // Assert // 测试断言阶段：验证行为和结果
    verify(admin).getTableMetadata(anyString(), anyString()); // 验证admin的getTableMetadata方法被调用了一次
    assertTransactionMetadata(actual); // 断言获取的事务元数据符合预期
  }

  @Test // JUnit5注解：标记此方法为测试方法
  public void getTransactionTableMetadata_CalledTwice_ShouldCallDistributedStorageAdminOnlyOnce() // 测试方法：验证两次调用getTransactionTableMetadata时，由于缓存机制，只调用一次DistributedStorageAdmin
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 测试准备阶段：创建TransactionTableMetadataManager实例和Get操作对象
    TransactionTableMetadataManager tableMetadataManager = // 创建事务表元数据管理器实例，缓存永不过期
        new TransactionTableMetadataManager(admin, -1); // 传入模拟的admin和缓存过期时间-1

    Get get = // 创建Get操作对象
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofText("c1", "aaa")).build(); // 设置命名空间、表名和分区键

    // Act // 测试执行阶段：调用两次getTransactionTableMetadata方法
    tableMetadataManager.getTransactionTableMetadata(get); // 第一次调用，应该从admin获取并缓存
    TransactionTableMetadata actual = tableMetadataManager.getTransactionTableMetadata(get); // 第二次调用，应该从缓存获取

    // Assert // 测试断言阶段：验证只调用一次admin，且结果正确
    verify(admin).getTableMetadata(anyString(), anyString()); // 验证admin的getTableMetadata方法只被调用了一次
    assertTransactionMetadata(actual); // 断言获取的事务元数据符合预期
  }

  @Test // JUnit5注解：标记此方法为测试方法
  public void // 测试方法：验证缓存过期后再次调用getTransactionTableMetadata时，会重新调用DistributedStorageAdmin
      getTransactionTableMetadata_CalledAfterCacheExpiration_ShouldCallDistributedStorageAdminAgain() // 方法名：缓存过期后调用应再次调用DistributedStorageAdmin
          throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 测试准备阶段：创建TransactionTableMetadataManager实例，设置缓存过期时间为1秒
    TransactionTableMetadataManager tableMetadataManager = // 创建事务表元数据管理器实例
        new TransactionTableMetadataManager(admin, 1); // 缓存过期时间设为1秒

    Get get = // 创建Get操作对象
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofText("c1", "aaa")).build(); // 设置命名空间、表名和分区键

    // Act // 测试执行阶段：第一次调用，等待缓存过期，第二次调用
    tableMetadataManager.getTransactionTableMetadata(get); // 第一次调用，从admin获取并缓存
    // Wait for cache to be expired // 等待缓存过期
    Uninterruptibles.sleepUninterruptibly(1200, TimeUnit.MILLISECONDS); // 不可中断地休眠1200毫秒，确保缓存过期
    TransactionTableMetadata actual = tableMetadataManager.getTransactionTableMetadata(get); // 第二次调用，缓存已过期，应重新从admin获取

    // Assert // 测试断言阶段：验证admin被调用两次，且结果正确
    verify(admin, times(2)).getTableMetadata(anyString(), anyString()); // 验证admin的getTableMetadata方法被调用了两次
    assertTransactionMetadata(actual); // 断言获取的事务元数据符合预期
  }

  @Test // JUnit5注解：标记此方法为测试方法
  public void getTransactionTableMetadata_TableNotFound_ShouldReturnNull() // 测试方法：验证表不存在时，getTransactionTableMetadata返回null
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 测试准备阶段：创建TransactionTableMetadataManager实例，设置admin返回null
    TransactionTableMetadataManager tableMetadataManager = // 创建事务表元数据管理器实例
        new TransactionTableMetadataManager(admin, -1); // 缓存永不过期

    when(admin.getTableMetadata("ns", "tbl")).thenReturn(null); // 设置模拟行为：当查询"ns"."tbl"表时返回null，表示表不存在

    Get get = // 创建Get操作对象
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofText("c1", "aaa")).build(); // 设置命名空间、表名和分区键

    // Act // 测试执行阶段：调用getTransactionTableMetadata方法
    TransactionTableMetadata actual = tableMetadataManager.getTransactionTableMetadata(get); // 获取事务表元数据

    // Assert // 测试断言阶段：验证admin被调用，且返回null
    verify(admin).getTableMetadata("ns", "tbl"); // 验证admin的getTableMetadata方法被调用
    assertThat(actual).isNull(); // 断言返回的实际结果为null
  }

  @Test // JUnit5注解：标记此方法为测试方法
  public void // 测试方法：验证表不存在时两次调用getTransactionTableMetadata，由于不缓存null值，会调用两次DistributedStorageAdmin
      getTransactionTableMetadata_TableNotFoundCalledTwice_ShouldCallDistributedStorageAdminTwice() // 方法名：表不存在时两次调用应调用两次DistributedStorageAdmin
          throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 测试准备阶段：创建TransactionTableMetadataManager实例，设置admin返回null
    TransactionTableMetadataManager tableMetadataManager = // 创建事务表元数据管理器实例
        new TransactionTableMetadataManager(admin, -1); // 缓存永不过期

    when(admin.getTableMetadata("ns", "tbl")).thenReturn(null); // 设置模拟行为：当查询"ns"."tbl"表时返回null

    Get get = // 创建Get操作对象
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofText("c1", "aaa")).build(); // 设置命名空间、表名和分区键

    // Act // 测试执行阶段：调用两次getTransactionTableMetadata方法
    tableMetadataManager.getTransactionTableMetadata(get); // 第一次调用，从admin获取null
    TransactionTableMetadata actual = tableMetadataManager.getTransactionTableMetadata(get); // 第二次调用，由于null不缓存，再次从admin获取

    // Assert // 测试断言阶段：验证admin被调用两次，且返回null
    verify(admin, times(2)).getTableMetadata("ns", "tbl"); // 验证admin的getTableMetadata方法被调用了两次
    assertThat(actual).isNull(); // 断言返回的实际结果为null
  }

  @Test // JUnit5注解：标记此方法为测试方法
  public void // 测试方法：验证当admin抛出ExecutionException时，getTransactionTableMetadata会抛出ExecutionException
      getTransactionTableMetadata_ExecutionExceptionThrownByAdmin_ShouldThrowExecutionException() // 方法名：admin抛出ExecutionException时应抛出ExecutionException
          throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 测试准备阶段：创建TransactionTableMetadataManager实例，设置admin抛出ExecutionException
    TransactionTableMetadataManager tableMetadataManager = // 创建事务表元数据管理器实例
        new TransactionTableMetadataManager(admin, -1); // 缓存永不过期

    ExecutionException expectedException = mock(ExecutionException.class); // 创建模拟的ExecutionException对象
    when(admin.getTableMetadata("ns", "tbl")).thenThrow(expectedException); // 设置模拟行为：当查询表时抛出ExecutionException

    Get get = // 创建Get操作对象
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofText("c1", "aaa")).build(); // 设置命名空间、表名和分区键

    // Act // 测试执行阶段：调用getTransactionTableMetadata方法并验证抛出异常
    assertThatThrownBy(() -> tableMetadataManager.getTransactionTableMetadata(get)) // 断言lambda表达式会抛出异常
        .isInstanceOf(ExecutionException.class) // 验证抛出的异常是ExecutionException类型
        .hasCause(expectedException); // 验证异常的原因是预期的expectedException

    // Assert // 测试断言阶段：验证admin被调用
    verify(admin).getTableMetadata("ns", "tbl"); // 验证admin的getTableMetadata方法被调用
  }

  @Test // JUnit5注解：标记此方法为测试方法
  public void // 测试方法：验证当admin抛出RuntimeException时，getTransactionTableMetadata会抛出RuntimeException
      getTransactionTableMetadata_RuntimeExceptionThrownByAdmin_ShouldThrowRuntimeException() // 方法名：admin抛出RuntimeException时应抛出RuntimeException
          throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 测试准备阶段：创建TransactionTableMetadataManager实例，设置admin抛出RuntimeException
    TransactionTableMetadataManager tableMetadataManager = // 创建事务表元数据管理器实例
        new TransactionTableMetadataManager(admin, -1); // 缓存永不过期

    IllegalArgumentException illegalArgumentException = mock(IllegalArgumentException.class); // 创建模拟的IllegalArgumentException对象
    when(admin.getTableMetadata("ns", "tbl")).thenThrow(illegalArgumentException); // 设置模拟行为：当查询表时抛出IllegalArgumentException

    Get get = // 创建Get操作对象
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofText("c1", "aaa")).build(); // 设置命名空间、表名和分区键

    // Act // 测试执行阶段：调用getTransactionTableMetadata方法并验证抛出异常
    assertThatThrownBy(() -> tableMetadataManager.getTransactionTableMetadata(get)) // 断言lambda表达式会抛出异常
        .isEqualTo(illegalArgumentException); // 验证抛出的异常是预期的illegalArgumentException

    // Assert // 测试断言阶段：验证admin被调用
    verify(admin).getTableMetadata("ns", "tbl"); // 验证admin的getTableMetadata方法被调用
  }

  private void assertTransactionMetadata(TransactionTableMetadata actual) { // 辅助方法：断言事务表元数据的各个属性是否符合预期
    assertThat(actual).isNotNull(); // 断言实际结果不为null
    assertThat(actual.getTableMetadata()).isEqualTo(tableMetadata); // 断言表元数据与预期的相等
    assertThat(actual.getPartitionKeyNames()) // 断言分区键名称集合
        .isEqualTo(new LinkedHashSet<>(Collections.singletonList(ACCOUNT_ID))); // 预期包含ACCOUNT_ID
    assertThat(actual.getClusteringKeyNames()) // 断言聚类键名称集合
        .isEqualTo(new LinkedHashSet<>(Collections.singletonList(ACCOUNT_TYPE))); // 预期包含ACCOUNT_TYPE
    assertThat(actual.getClusteringOrder(ACCOUNT_TYPE)).isEqualTo(Order.ASC); // 断言ACCOUNT_TYPE的聚类顺序为升序
    assertThat(actual.getClusteringOrders().get(ACCOUNT_TYPE)).isEqualTo(Order.ASC); // 断言聚类顺序映射中ACCOUNT_TYPE为升序
    assertThat(actual.getColumnNames()) // 断言列名集合
        .isEqualTo( // 预期包含所有业务列、事务元数据列和before image列
            new LinkedHashSet<>( // 使用LinkedHashSet保持顺序
                Arrays.asList( // 将所有列名转换为列表
                    ACCOUNT_ID, // 账户ID
                    ACCOUNT_TYPE, // 账户类型
                    BALANCE, // 余额
                    BRANCH, // 分行
                    Attribute.ID, // 事务ID
                    Attribute.STATE, // 事务状态
                    Attribute.VERSION, // 版本号
                    Attribute.PREPARED_AT, // 准备时间戳
                    Attribute.COMMITTED_AT, // 提交时间戳
                    Attribute.BEFORE_PREFIX + BALANCE, // 余额的before image
                    Attribute.BEFORE_PREFIX + BRANCH, // 分行的before image
                    Attribute.BEFORE_ID, // before image的事务ID
                    Attribute.BEFORE_STATE, // before image的事务状态
                    Attribute.BEFORE_VERSION, // before image的版本
                    Attribute.BEFORE_PREPARED_AT, // before image的准备时间戳
                    Attribute.BEFORE_COMMITTED_AT))); // before image的提交时间戳
    assertThat(actual.getColumnDataType(ACCOUNT_ID)).isEqualTo(DataType.INT); // 断言ACCOUNT_ID的数据类型为INT
    assertThat(actual.getColumnDataType(ACCOUNT_TYPE)).isEqualTo(DataType.INT); // 断言ACCOUNT_TYPE的数据类型为INT
    assertThat(actual.getColumnDataType(BALANCE)).isEqualTo(DataType.INT); // 断言BALANCE的数据类型为INT
    assertThat(actual.getColumnDataType(BRANCH)).isEqualTo(DataType.TEXT); // 断言BRANCH的数据类型为TEXT
    assertThat(actual.getColumnDataType(Attribute.ID)).isEqualTo(DataType.TEXT); // 断言事务ID的数据类型为TEXT
    assertThat(actual.getColumnDataType(Attribute.STATE)).isEqualTo(DataType.INT); // 断言事务状态的数据类型为INT
    assertThat(actual.getColumnDataType(Attribute.VERSION)).isEqualTo(DataType.INT); // 断言版本号的数据类型为INT
    assertThat(actual.getColumnDataType(Attribute.PREPARED_AT)).isEqualTo(DataType.BIGINT); // 断言准备时间戳的数据类型为BIGINT
    assertThat(actual.getColumnDataType(Attribute.COMMITTED_AT)).isEqualTo(DataType.BIGINT); // 断言提交时间戳的数据类型为BIGINT
    assertThat(actual.getColumnDataType(Attribute.BEFORE_PREFIX + BALANCE)).isEqualTo(DataType.INT); // 断言余额before image的数据类型为INT
    assertThat(actual.getColumnDataType(Attribute.BEFORE_PREFIX + BRANCH)).isEqualTo(DataType.TEXT); // 断言分行before image的数据类型为TEXT
    assertThat(actual.getColumnDataType(Attribute.BEFORE_ID)).isEqualTo(DataType.TEXT); // 断言before image事务ID的数据类型为TEXT
    assertThat(actual.getColumnDataType(Attribute.BEFORE_STATE)).isEqualTo(DataType.INT); // 断言before image事务状态的数据类型为INT
    assertThat(actual.getColumnDataType(Attribute.BEFORE_VERSION)).isEqualTo(DataType.INT); // 断言before image版本的数据类型为INT
    assertThat(actual.getColumnDataType(Attribute.BEFORE_PREPARED_AT)).isEqualTo(DataType.BIGINT); // 断言before image准备时间戳的数据类型为BIGINT
    assertThat(actual.getColumnDataType(Attribute.BEFORE_COMMITTED_AT)).isEqualTo(DataType.BIGINT); // 断言before image提交时间戳的数据类型为BIGINT
    assertThat(actual.getSecondaryIndexNames()) // 断言二级索引名称集合
        .isEqualTo(new HashSet<>(Collections.singletonList(BRANCH))); // 预期包含BRANCH
    assertThat(actual.getPrimaryKeyColumnNames()).containsExactly(ACCOUNT_ID, ACCOUNT_TYPE); // 断言主键列名包含ACCOUNT_ID和ACCOUNT_TYPE
    assertThat(actual.getTransactionMetaColumnNames()) // 断言事务元数据列名集合
        .isEqualTo( // 预期包含所有事务相关的元数据列
            new LinkedHashSet<>( // 使用LinkedHashSet保持顺序
                Arrays.asList( // 将所有事务元数据列名转换为列表
                    Attribute.ID, // 事务ID
                    Attribute.STATE, // 事务状态
                    Attribute.VERSION, // 版本号
                    Attribute.PREPARED_AT, // 准备时间戳
                    Attribute.COMMITTED_AT, // 提交时间戳
                    Attribute.BEFORE_PREFIX + BALANCE, // 余额的before image
                    Attribute.BEFORE_PREFIX + BRANCH, // 分行的before image
                    Attribute.BEFORE_ID, // before image的事务ID
                    Attribute.BEFORE_STATE, // before image的事务状态
                    Attribute.BEFORE_VERSION, // before image的版本
                    Attribute.BEFORE_PREPARED_AT, // before image的准备时间戳
                    Attribute.BEFORE_COMMITTED_AT))); // before image的提交时间戳
    assertThat(actual.getBeforeImageColumnNames()) // 断言before image列名集合
        .isEqualTo( // 预期包含所有before image相关的列
            new LinkedHashSet<>( // 使用LinkedHashSet保持顺序
                Arrays.asList( // 将所有before image列名转换为列表
                    Attribute.BEFORE_PREFIX + BALANCE, // 余额的before image
                    Attribute.BEFORE_PREFIX + BRANCH, // 分行的before image
                    Attribute.BEFORE_ID, // before image的事务ID
                    Attribute.BEFORE_STATE, // before image的事务状态
                    Attribute.BEFORE_VERSION, // before image的版本
                    Attribute.BEFORE_PREPARED_AT, // before image的准备时间戳
                    Attribute.BEFORE_COMMITTED_AT))); // before image的提交时间戳
    assertThat(actual.getAfterImageColumnNames()) // 断言after image列名集合
        .isEqualTo( // 预期包含所有after image相关的列（业务列+事务元数据列）
            new LinkedHashSet<>( // 使用LinkedHashSet保持顺序
                Arrays.asList( // 将所有after image列名转换为列表
                    ACCOUNT_ID, // 账户ID
                    ACCOUNT_TYPE, // 账户类型
                    BALANCE, // 余额
                    BRANCH, // 分行
                    Attribute.ID, // 事务ID
                    Attribute.STATE, // 事务状态
                    Attribute.VERSION, // 版本号
                    Attribute.PREPARED_AT, // 准备时间戳
                    Attribute.COMMITTED_AT))); // 提交时间戳
  } // 方法结束
} // 类结束