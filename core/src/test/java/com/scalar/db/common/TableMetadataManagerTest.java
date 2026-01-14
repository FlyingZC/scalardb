package com.scalar.db.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.google.common.util.concurrent.Uninterruptibles;
import com.scalar.db.api.DistributedStorageAdmin;
import com.scalar.db.api.Get;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.DataType;
import com.scalar.db.io.Key;
import com.scalar.db.util.ThrowableFunction;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class TableMetadataManagerTest { // TableMetadataManager的单元测试类，用于验证表元数据管理器的缓存机制、过期策略和异常处理功能

  @Mock private DistributedStorageAdmin admin; // Mock对象，模拟分布式存储管理接口，用于测试TableMetadataManager与底层存储的交互

  @Mock
  private ThrowableFunction<TableMetadataManager.TableKey, TableMetadata, Exception>
      getTableMetadataFunc; // Mock函数对象，模拟获取表元数据的自定义函数，用于测试使用自定义函数构造的TableMetadataManager

  @BeforeEach
  public void setUp() throws Exception { // 测试前置设置方法，在每个测试方法执行前初始化Mock对象
    MockitoAnnotations.openMocks(this).close(); // 初始化所有@Mock注解的字段，并自动关闭Mockito会话
  }

  @Test
  public void getTableMetadata_CalledOnce_ShouldCallDistributedStorageAdminOnce() // 测试方法：验证首次调用getTableMetadata时，应该只调用一次DistributedStorageAdmin的getTableMetadata方法
      throws ExecutionException {
    // Arrange
    TableMetadataManager tableMetadataManager = new TableMetadataManager(admin, -1); // 创建TableMetadataManager实例，设置缓存过期时间为-1（表示永不过期）

    TableMetadata expectedTableMetadata = // 构建预期的表元数据对象，包含两个INT类型列c1和c2，其中c1为分区键
        TableMetadata.newBuilder()
            .addColumn("c1", DataType.INT)
            .addColumn("c2", DataType.INT)
            .addPartitionKey("c1")
            .build();

    when(admin.getTableMetadata("ns", "tbl")).thenReturn(expectedTableMetadata); // Mock admin的getTableMetadata方法，当查询ns.tbl表时返回预期的元数据

    Get get = // 创建Get操作对象，指定命名空间为ns，表名为tbl，分区键c1的值为aaa
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofText("c1", "aaa")).build();

    // Act
    TableMetadata actualTableMetadata = tableMetadataManager.getTableMetadata(get); // 调用TableMetadataManager的getTableMetadata方法，传入Get操作对象，获取实际的表元数据

    // Assert
    verify(admin).getTableMetadata("ns", "tbl"); // 验证admin的getTableMetadata方法被调用了一次，参数为ns和tbl
    assertThat(actualTableMetadata).isEqualTo(expectedTableMetadata); // 断言实际获取的表元数据与预期的元数据相等
  }

  @Test
  public void getTableMetadata_CalledTwice_ShouldCallDistributedStorageAdminOnlyOnce() // 测试方法：验证连续两次调用getTableMetadata时，由于缓存机制，应该只调用一次DistributedStorageAdmin的getTableMetadata方法
      throws ExecutionException {
    // Arrange
    TableMetadataManager tableMetadataManager = new TableMetadataManager(admin, -1); // 创建TableMetadataManager实例，设置缓存过期时间为-1（表示永不过期）

    TableMetadata expectedTableMetadata = // 构建预期的表元数据对象，包含两个INT类型列c1和c2，其中c1为分区键
        TableMetadata.newBuilder()
            .addColumn("c1", DataType.INT)
            .addColumn("c2", DataType.INT)
            .addPartitionKey("c1")
            .build();

    when(admin.getTableMetadata("ns", "tbl")).thenReturn(expectedTableMetadata); // Mock admin的getTableMetadata方法，当查询ns.tbl表时返回预期的元数据

    Get get = // 创建Get操作对象，指定命名空间为ns，表名为tbl，分区键c1的值为aaa
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofText("c1", "aaa")).build();

    // Act
    tableMetadataManager.getTableMetadata(get); // 第一次调用getTableMetadata方法，此时会从admin获取元数据并缓存
    TableMetadata actualTableMetadata = tableMetadataManager.getTableMetadata(get); // 第二次调用getTableMetadata方法，此时应该直接从缓存返回，不再调用admin

    // Assert
    verify(admin).getTableMetadata("ns", "tbl"); // 验证admin的getTableMetadata方法只被调用了一次，证明缓存生效
    assertThat(actualTableMetadata).isEqualTo(expectedTableMetadata); // 断言第二次获取的表元数据与预期的元数据相等
  }

  @Test
  public void getTableMetadata_CalledAfterCacheExpiration_ShouldCallDistributedStorageAdminAgain() // 测试方法：验证在缓存过期后再次调用getTableMetadata时，应该重新调用DistributedStorageAdmin的getTableMetadata方法
      throws ExecutionException {
    // Arrange
    TableMetadataManager tableMetadataManager = new TableMetadataManager(admin, 1L); // 创建TableMetadataManager实例，设置缓存过期时间为1秒

    TableMetadata expectedTableMetadata = // 构建预期的表元数据对象，包含两个INT类型列c1和c2，其中c1为分区键
        TableMetadata.newBuilder()
            .addColumn("c1", DataType.INT)
            .addColumn("c2", DataType.INT)
            .addPartitionKey("c1")
            .build();

    when(admin.getTableMetadata("ns", "tbl")).thenReturn(expectedTableMetadata); // Mock admin的getTableMetadata方法，当查询ns.tbl表时返回预期的元数据

    Get get = // 创建Get操作对象，指定命名空间为ns，表名为tbl，分区键c1的值为aaa
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofText("c1", "aaa")).build();

    // Act
    tableMetadataManager.getTableMetadata(get); // 第一次调用getTableMetadata方法，此时会从admin获取元数据并缓存
    // Wait for cache to be expired
    Uninterruptibles.sleepUninterruptibly(1200, TimeUnit.MILLISECONDS); // 等待1200毫秒，确保缓存已过期（缓存过期时间为1秒）
    TableMetadata actualTableMetadata = tableMetadataManager.getTableMetadata(get); // 缓存过期后再次调用getTableMetadata方法，此时应该重新从admin获取元数据

    // Assert
    verify(admin, times(2)).getTableMetadata("ns", "tbl"); // 验证admin的getTableMetadata方法被调用了两次，证明缓存过期后重新获取
    assertThat(actualTableMetadata).isEqualTo(expectedTableMetadata); // 断言获取的表元数据与预期的元数据相等
  }

  @Test
  public void getTableMetadata_TableNotFound_ShouldReturnNull() throws ExecutionException { // 测试方法：验证当表不存在时，getTableMetadata应该返回null
    // Arrange
    TableMetadataManager tableMetadataManager = new TableMetadataManager(admin, -1); // 创建TableMetadataManager实例，设置缓存过期时间为-1（表示永不过期）

    when(admin.getTableMetadata("ns", "tbl")).thenReturn(null); // Mock admin的getTableMetadata方法，当查询ns.tbl表时返回null，表示表不存在

    Get get = // 创建Get操作对象，指定命名空间为ns，表名为tbl，分区键c1的值为aaa
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofText("c1", "aaa")).build();

    // Act
    TableMetadata actualTableMetadata = tableMetadataManager.getTableMetadata(get); // 调用TableMetadataManager的getTableMetadata方法，获取实际的表元数据

    // Assert
    verify(admin).getTableMetadata("ns", "tbl"); // 验证admin的getTableMetadata方法被调用了一次
    assertThat(actualTableMetadata).isNull(); // 断言获取的表元数据为null，证明正确处理了表不存在的情况
  }

  @Test
  public void getTableMetadata_TableNotFoundCalledTwice_ShouldCallDistributedStorageAdminTwice() // 测试方法：验证当表不存在时，连续两次调用getTableMetadata，由于null值不会被缓存，应该调用两次DistributedStorageAdmin的getTableMetadata方法
      throws ExecutionException {
    // Arrange
    TableMetadataManager tableMetadataManager = new TableMetadataManager(admin, -1); // 创建TableMetadataManager实例，设置缓存过期时间为-1（表示永不过期）

    when(admin.getTableMetadata("ns", "tbl")).thenReturn(null); // Mock admin的getTableMetadata方法，当查询ns.tbl表时返回null，表示表不存在

    Get get = // 创建Get操作对象，指定命名空间为ns，表名为tbl，分区键c1的值为aaa
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofText("c1", "aaa")).build();

    // Act
    tableMetadataManager.getTableMetadata(get); // 第一次调用getTableMetadata方法，从admin获取null结果
    TableMetadata actualTableMetadata = tableMetadataManager.getTableMetadata(get); // 第二次调用getTableMetadata方法，由于null值不被缓存，再次从admin获取

    // Assert
    verify(admin, times(2)).getTableMetadata("ns", "tbl"); // 验证admin的getTableMetadata方法被调用了两次，证明null值不会被缓存
    assertThat(actualTableMetadata).isNull(); // 断言获取的表元数据为null
  }

  @Test
  public void getTableMetadata_ExecutionExceptionThrownByAdmin_ShouldThrowExecutionException() // 测试方法：验证当admin的getTableMetadata方法抛出ExecutionException时，TableMetadataManager应该抛出ExecutionException
      throws ExecutionException {
    // Arrange
    TableMetadataManager tableMetadataManager = new TableMetadataManager(admin, 1L); // 创建TableMetadataManager实例，设置缓存过期时间为1秒

    ExecutionException expectedException = mock(ExecutionException.class); // 创建一个ExecutionException的Mock对象
    when(admin.getTableMetadata("ns", "tbl")).thenThrow(expectedException); // Mock admin的getTableMetadata方法，当查询ns.tbl表时抛出ExecutionException

    Get get = // 创建Get操作对象，指定命名空间为ns，表名为tbl，分区键c1的值为aaa
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofText("c1", "aaa")).build();

    // Act
    assertThatThrownBy(() -> tableMetadataManager.getTableMetadata(get)) // 验证调用getTableMetadata方法时会抛出ExecutionException
        .isInstanceOf(ExecutionException.class) // 断言抛出的异常类型为ExecutionException
        .hasCause(expectedException); // 断言异常的cause为预期的ExecutionException

    // Assert
    verify(admin).getTableMetadata("ns", "tbl"); // 验证admin的getTableMetadata方法被调用了一次
  }

  @Test
  public void getTableMetadata_RuntimeExceptionThrownByAdmin_ShouldThrowRuntimeException() // 测试方法：验证当admin的getTableMetadata方法抛出RuntimeException时，TableMetadataManager应该抛出RuntimeException
      throws ExecutionException {
    // Arrange
    TableMetadataManager tableMetadataManager = new TableMetadataManager(admin, 1L); // 创建TableMetadataManager实例，设置缓存过期时间为1秒

    IllegalArgumentException illegalArgumentException = mock(IllegalArgumentException.class); // 创建一个IllegalArgumentException的Mock对象
    when(admin.getTableMetadata("ns", "tbl")).thenThrow(illegalArgumentException); // Mock admin的getTableMetadata方法，当查询ns.tbl表时抛出IllegalArgumentException

    Get get = // 创建Get操作对象，指定命名空间为ns，表名为tbl，分区键c1的值为aaa
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofText("c1", "aaa")).build();

    // Act
    assertThatThrownBy(() -> tableMetadataManager.getTableMetadata(get)) // 验证调用getTableMetadata方法时会抛出RuntimeException
        .isEqualTo(illegalArgumentException); // 断言抛出的异常为预期的IllegalArgumentException

    // Assert
    verify(admin).getTableMetadata("ns", "tbl"); // 验证admin的getTableMetadata方法被调用了一次
  }

  @Test
  public void
      getTableMetadata_WithGetTableMetadataFunc_CalledOnce_ShouldCallDistributedStorageAdminOnce() // 测试方法：验证使用自定义getTableMetadataFunc构造TableMetadataManager时，首次调用getTableMetadata应该调用一次自定义函数
          throws Exception {
    // Arrange
    TableMetadataManager tableMetadataManager = new TableMetadataManager(getTableMetadataFunc, -1); // 使用getTableMetadataFunc创建TableMetadataManager实例，设置缓存过期时间为-1（表示永不过期）

    TableMetadata expectedTableMetadata = // 构建预期的表元数据对象，包含两个INT类型列c1和c2，其中c1为分区键
        TableMetadata.newBuilder()
            .addColumn("c1", DataType.INT)
            .addColumn("c2", DataType.INT)
            .addPartitionKey("c1")
            .build();

    when(getTableMetadataFunc.apply(new TableMetadataManager.TableKey("ns", "tbl"))) // Mock getTableMetadataFunc的apply方法，当查询ns.tbl表时返回预期的元数据
        .thenReturn(expectedTableMetadata);

    Get get = // 创建Get操作对象，指定命名空间为ns，表名为tbl，分区键c1的值为aaa
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofText("c1", "aaa")).build();

    // Act
    TableMetadata actualTableMetadata = tableMetadataManager.getTableMetadata(get); // 调用TableMetadataManager的getTableMetadata方法，传入Get操作对象，获取实际的表元数据

    // Assert
    verify(getTableMetadataFunc).apply(new TableMetadataManager.TableKey("ns", "tbl")); // 验证getTableMetadataFunc的apply方法被调用了一次，参数为ns.tbl的TableKey
    assertThat(actualTableMetadata).isEqualTo(expectedTableMetadata); // 断言实际获取的表元数据与预期的元数据相等
  }

  @Test
  public void
      getTableMetadata_WithGetTableMetadataFunc_CalledTwice_ShouldCallDistributedStorageAdminOnlyOnce() // 测试方法：验证使用自定义getTableMetadataFunc构造TableMetadataManager时，连续两次调用getTableMetadata应该只调用一次自定义函数（因为缓存机制）
          throws Exception {
    // Arrange
    TableMetadataManager tableMetadataManager = new TableMetadataManager(getTableMetadataFunc, -1); // 使用getTableMetadataFunc创建TableMetadataManager实例，设置缓存过期时间为-1（表示永不过期）

    TableMetadata expectedTableMetadata = // 构建预期的表元数据对象，包含两个INT类型列c1和c2，其中c1为分区键
        TableMetadata.newBuilder()
            .addColumn("c1", DataType.INT)
            .addColumn("c2", DataType.INT)
            .addPartitionKey("c1")
            .build();

    when(getTableMetadataFunc.apply(new TableMetadataManager.TableKey("ns", "tbl"))) // Mock getTableMetadataFunc的apply方法，当查询ns.tbl表时返回预期的元数据
        .thenReturn(expectedTableMetadata);

    Get get = // 创建Get操作对象，指定命名空间为ns，表名为tbl，分区键c1的值为aaa
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofText("c1", "aaa")).build();

    // Act
    tableMetadataManager.getTableMetadata(get); // 第一次调用getTableMetadata方法，此时会从getTableMetadataFunc获取元数据并缓存
    TableMetadata actualTableMetadata = tableMetadataManager.getTableMetadata(get); // 第二次调用getTableMetadata方法，此时应该直接从缓存返回，不再调用getTableMetadataFunc

    // Assert
    verify(getTableMetadataFunc).apply(new TableMetadataManager.TableKey("ns", "tbl")); // 验证getTableMetadataFunc的apply方法只被调用了一次，证明缓存生效
    assertThat(actualTableMetadata).isEqualTo(expectedTableMetadata); // 断言第二次获取的表元数据与预期的元数据相等
  }

  @Test
  public void
      getTableMetadata_WithGetTableMetadataFunc_CalledAfterCacheExpiration_ShouldCallDistributedStorageAdminAgain() // 测试方法：验证使用自定义getTableMetadataFunc构造TableMetadataManager时，在缓存过期后再次调用getTableMetadata应该重新调用自定义函数
          throws Exception {
    // Arrange
    TableMetadataManager tableMetadataManager = // 使用getTableMetadataFunc创建TableMetadataManager实例，设置缓存过期时间为1秒
        new TableMetadataManager(getTableMetadataFunc, 1L); // one second

    TableMetadata expectedTableMetadata = // 构建预期的表元数据对象，包含两个INT类型列c1和c2，其中c1为分区键
        TableMetadata.newBuilder()
            .addColumn("c1", DataType.INT)
            .addColumn("c2", DataType.INT)
            .addPartitionKey("c1")
            .build();

    when(getTableMetadataFunc.apply(new TableMetadataManager.TableKey("ns", "tbl"))) // Mock getTableMetadataFunc的apply方法，当查询ns.tbl表时返回预期的元数据
        .thenReturn(expectedTableMetadata);

    Get get = // 创建Get操作对象，指定命名空间为ns，表名为tbl，分区键c1的值为aaa
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofText("c1", "aaa")).build();

    // Act
    tableMetadataManager.getTableMetadata(get); // 第一次调用getTableMetadata方法，此时会从getTableMetadataFunc获取元数据并缓存
    // Wait for cache to be expired
    Uninterruptibles.sleepUninterruptibly(1200, TimeUnit.MILLISECONDS); // 等待1200毫秒，确保缓存已过期（缓存过期时间为1秒）
    TableMetadata actualTableMetadata = tableMetadataManager.getTableMetadata(get); // 缓存过期后再次调用getTableMetadata方法，此时应该重新从getTableMetadataFunc获取元数据

    // Assert
    verify(getTableMetadataFunc, times(2)).apply(new TableMetadataManager.TableKey("ns", "tbl")); // 验证getTableMetadataFunc的apply方法被调用了两次，证明缓存过期后重新获取
    assertThat(actualTableMetadata).isEqualTo(expectedTableMetadata); // 断言获取的表元数据与预期的元数据相等
  }

  @Test
  public void getTableMetadata_WithGetTableMetadataFunc_TableNotFound_ShouldReturnNull() // 测试方法：验证使用自定义getTableMetadataFunc构造TableMetadataManager时，当表不存在时，getTableMetadata应该返回null
      throws Exception {
    // Arrange
    TableMetadataManager tableMetadataManager = new TableMetadataManager(getTableMetadataFunc, -1); // 使用getTableMetadataFunc创建TableMetadataManager实例，设置缓存过期时间为-1（表示永不过期）

    when(getTableMetadataFunc.apply(new TableMetadataManager.TableKey("ns", "tbl"))) // Mock getTableMetadataFunc的apply方法，当查询ns.tbl表时返回null，表示表不存在
        .thenReturn(null);

    Get get = // 创建Get操作对象，指定命名空间为ns，表名为tbl，分区键c1的值为aaa
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofText("c1", "aaa")).build();

    // Act
    TableMetadata actualTableMetadata = tableMetadataManager.getTableMetadata(get); // 调用TableMetadataManager的getTableMetadata方法，获取实际的表元数据

    // Assert
    verify(getTableMetadataFunc).apply(new TableMetadataManager.TableKey("ns", "tbl")); // 验证getTableMetadataFunc的apply方法被调用了一次
    assertThat(actualTableMetadata).isNull(); // 断言获取的表元数据为null，证明正确处理了表不存在的情况
  }

  @Test
  public void
      getTableMetadata_WithGetTableMetadataFunc_TableNotFoundCalledTwice_ShouldCallGetTableMetadataFuncTwice() // 测试方法：验证使用自定义getTableMetadataFunc构造TableMetadataManager时，当表不存在时，连续两次调用getTableMetadata应该调用两次自定义函数（因为null值不会被缓存）
          throws Exception {
    // Arrange
    TableMetadataManager tableMetadataManager = new TableMetadataManager(getTableMetadataFunc, -1); // 使用getTableMetadataFunc创建TableMetadataManager实例，设置缓存过期时间为-1（表示永不过期）

    when(getTableMetadataFunc.apply(new TableMetadataManager.TableKey("ns", "tbl"))) // Mock getTableMetadataFunc的apply方法，当查询ns.tbl表时返回null，表示表不存在
        .thenReturn(null);

    Get get = // 创建Get操作对象，指定命名空间为ns，表名为tbl，分区键c1的值为aaa
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofText("c1", "aaa")).build();

    // Act
    tableMetadataManager.getTableMetadata(get); // 第一次调用getTableMetadata方法，从getTableMetadataFunc获取null结果
    TableMetadata actualTableMetadata = tableMetadataManager.getTableMetadata(get); // 第二次调用getTableMetadata方法，由于null值不被缓存，再次从getTableMetadataFunc获取

    // Assert
    verify(getTableMetadataFunc, times(2)).apply(new TableMetadataManager.TableKey("ns", "tbl")); // 验证getTableMetadataFunc的apply方法被调用了两次，证明null值不会被缓存
    assertThat(actualTableMetadata).isNull(); // 断言获取的表元数据为null
  }

  @Test
  public void getTableMetadata_ExceptionThrownByGetTableMetadataFunc_ShouldThrowExecutionException() // 测试方法：验证使用自定义getTableMetadataFunc构造TableMetadataManager时，当getTableMetadataFunc抛出Exception时，TableMetadataManager应该抛出ExecutionException
      throws Exception {
    // Arrange
    TableMetadataManager tableMetadataManager = // 使用getTableMetadataFunc创建TableMetadataManager实例，设置缓存过期时间为1秒
        new TableMetadataManager(getTableMetadataFunc, 1L); // one second

    ExecutionException expectedException = mock(ExecutionException.class); // 创建一个ExecutionException的Mock对象
    when(getTableMetadataFunc.apply(new TableMetadataManager.TableKey("ns", "tbl"))) // Mock getTableMetadataFunc的apply方法，当查询ns.tbl表时抛出ExecutionException
        .thenThrow(expectedException);

    Get get = // 创建Get操作对象，指定命名空间为ns，表名为tbl，分区键c1的值为aaa
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofText("c1", "aaa")).build();

    // Act
    assertThatThrownBy(() -> tableMetadataManager.getTableMetadata(get)) // 验证调用getTableMetadata方法时会抛出ExecutionException
        .isInstanceOf(ExecutionException.class) // 断言抛出的异常类型为ExecutionException
        .hasCause(expectedException); // 断言异常的cause为预期的ExecutionException

    // Assert
    verify(getTableMetadataFunc).apply(new TableMetadataManager.TableKey("ns", "tbl")); // 验证getTableMetadataFunc的apply方法被调用了一次
  }

  @Test
  public void
      getTableMetadata_RuntimeExceptionThrownByGetTableMetadataFunc_ShouldThrowRuntimeException() // 测试方法：验证使用自定义getTableMetadataFunc构造TableMetadataManager时，当getTableMetadataFunc抛出RuntimeException时，TableMetadataManager应该抛出RuntimeException
          throws Exception {
    // Arrange
    TableMetadataManager tableMetadataManager = // 使用getTableMetadataFunc创建TableMetadataManager实例，设置缓存过期时间为1秒
        new TableMetadataManager(getTableMetadataFunc, 1L); // one second

    IllegalArgumentException illegalArgumentException = mock(IllegalArgumentException.class); // 创建一个IllegalArgumentException的Mock对象
    when(getTableMetadataFunc.apply(new TableMetadataManager.TableKey("ns", "tbl"))) // Mock getTableMetadataFunc的apply方法，当查询ns.tbl表时抛出IllegalArgumentException
        .thenThrow(illegalArgumentException);

    Get get = // 创建Get操作对象，指定命名空间为ns，表名为tbl，分区键c1的值为aaa
        Get.newBuilder().namespace("ns").table("tbl").partitionKey(Key.ofText("c1", "aaa")).build();

    // Act
    assertThatThrownBy(() -> tableMetadataManager.getTableMetadata(get)) // 验证调用getTableMetadata方法时会抛出RuntimeException
        .isEqualTo(illegalArgumentException); // 断言抛出的异常为预期的IllegalArgumentException

    // Assert
    verify(getTableMetadataFunc).apply(new TableMetadataManager.TableKey("ns", "tbl")); // 验证getTableMetadataFunc的apply方法被调用了一次
  }
}