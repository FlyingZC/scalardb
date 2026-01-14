package com.scalar.db.storage.dynamo; // DynamoDB存储实现的包声明，包含DynamoDB相关的操作检查器

import static com.scalar.db.api.ConditionBuilder.column; // 导入条件构建器的静态方法，用于构建列条件
import static com.scalar.db.api.ConditionBuilder.deleteIf; // 导入Delete操作的条件构建静态方法
import static com.scalar.db.api.ConditionBuilder.deleteIfExists; // 导入Delete操作的存在性条件构建静态方法
import static com.scalar.db.api.ConditionBuilder.putIf; // 导入Put操作的条件构建静态方法
import static com.scalar.db.api.ConditionBuilder.putIfExists; // 导入Put操作的存在性条件构建静态方法
import static com.scalar.db.api.ConditionBuilder.putIfNotExists; // 导入Put操作的不存在性条件构建静态方法
import static org.assertj.core.api.Assertions.assertThatCode; // 导入断言库的代码执行验证方法
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入断言库的异常抛出验证方法
import static org.mockito.ArgumentMatchers.any; // 导入Mockito的任意参数匹配器
import static org.mockito.Mockito.when; // 导入Mockito的when方法用于模拟方法调用
import static org.mockito.MockitoAnnotations.openMocks; // 导入Mockito注解初始化方法

import com.scalar.db.api.Delete; // 导入Delete操作类
import com.scalar.db.api.MutationCondition; // 导入变更条件接口
import com.scalar.db.api.Put; // 导入Put操作类
import com.scalar.db.api.StorageInfo; // 导入存储信息接口
import com.scalar.db.api.TableMetadata; // 导入表元数据接口
import com.scalar.db.common.StorageInfoImpl; // 导入存储信息实现类
import com.scalar.db.common.StorageInfoProvider; // 导入存储信息提供者接口
import com.scalar.db.common.TableMetadataManager; // 导入表元数据管理器接口
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类
import com.scalar.db.io.DataType; // 导入数据类型枚举
import com.scalar.db.io.Key; // 导入键类，用于定义分区键和聚类键
import java.util.Arrays; // 导入Java数组工具类
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，用于测试方法前初始化
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于创建模拟对象

public class DynamoOperationCheckerTest { // DynamoDB操作检查器的测试类，验证操作检查器的各种边界条件和异常场景

  private static final String NAMESPACE_NAME = "n1"; // 常量定义，测试用的命名空间名称
  private static final String TABLE_NAME = "t1"; // 常量定义，测试用的表名称
  private static final String PKEY1 = "p1"; // 常量定义，测试用的第一个分区键名称
  private static final String CKEY1 = "c1"; // 常量定义，测试用的第一个聚类键名称
  private static final String COL1 = "v1"; // 常量定义，测试用的第一个普通列名称
  private static final String COL2 = "v2"; // 常量定义，测试用的第二个普通列名称
  private static final String COL3 = "v3"; // 常量定义，测试用的第三个普通列名称
  private static final String COL4 = "v4"; // 常量定义，测试用的第四个普通列名称
  private static final StorageInfo STORAGE_INFO = // 常量定义，测试用的存储信息对象，指定存储类型为DynamoDB，原子性单元为存储级别，最大分区数为100，不支持事务
      new StorageInfoImpl("dynamo", StorageInfo.MutationAtomicityUnit.STORAGE, 100, false);

  @Mock private DatabaseConfig databaseConfig; // 使用Mock注解创建数据库配置的模拟对象
  @Mock private TableMetadataManager metadataManager; // 使用Mock注解创建表元数据管理器的模拟对象
  @Mock private StorageInfoProvider storageInfoProvider; // 使用Mock注解创建存储信息提供者的模拟对象
  private DynamoOperationChecker operationChecker; // 被测试的DynamoDB操作检查器实例

  @BeforeEach // JUnit5注解，在每个测试方法执行前运行
  public void setUp() throws Exception { // 测试初始化方法，设置测试环境
    openMocks(this).close(); // 初始化所有使用@Mock注解的模拟对象
    TableMetadata tableMetadata = // 创建测试用的表元数据对象，定义表结构
        TableMetadata.newBuilder()
            .addColumn(PKEY1, DataType.INT) // 添加分区键列p1，类型为INT
            .addColumn(CKEY1, DataType.INT) // 添加聚类键列c1，类型为INT
            .addColumn(COL1, DataType.INT) // 添加普通列v1，类型为INT，并设置为二级索引
            .addColumn(COL2, DataType.BOOLEAN) // 添加普通列v2，类型为BOOLEAN
            .addColumn(COL3, DataType.TEXT) // 添加普通列v3，类型为TEXT，并设置为二级索引
            .addColumn(COL4, DataType.BLOB) // 添加普通列v4，类型为BLOB，并设置为二级索引
            .addPartitionKey(PKEY1) // 设置p1为分区键
            .addClusteringKey(CKEY1) // 设置c1为聚类键
            .addSecondaryIndex(COL1) // 为v1列添加二级索引
            .addSecondaryIndex(COL3) // 为v3列添加二级索引
            .addSecondaryIndex(COL4) // 为v4列添加二级索引
            .build(); // 构建表元数据对象
    when(metadataManager.getTableMetadata(any())).thenReturn(tableMetadata); // 模拟metadataManager的getTableMetadata方法，使其返回上面创建的表元数据
    when(storageInfoProvider.getStorageInfo(any())).thenReturn(STORAGE_INFO); // 模拟storageInfoProvider的getStorageInfo方法，使其返回上面创建的存储信息
    operationChecker = // 创建DynamoOperationChecker实例，注入模拟的依赖对象
        new DynamoOperationChecker(databaseConfig, metadataManager, storageInfoProvider);
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void check_ForPutWithNullIndex_ShouldThrowIllegalArgumentException() { // 测试方法：验证当Put操作包含null值的索引列时，应该抛出IllegalArgumentException异常
    // Arrange // 准备阶段：创建测试数据
    Put put = // 创建一个Put操作对象
        Put.newBuilder()
            .table(TABLE_NAME) // 设置表名
            .partitionKey(Key.ofInt(PKEY1, 0)) // 设置分区键p1的值为0
            .clusteringKey(Key.ofInt(CKEY1, 0)) // 设置聚类键c1的值为0
            .intValue(COL1, null) // 设置索引列v1的值为null，这是非法的
            .build(); // 构建Put对象

    // Act Assert // 执行和断言阶段：验证操作检查器是否抛出异常
    assertThatThrownBy(() -> operationChecker.check(put)) // 断言调用check方法时会抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型为IllegalArgumentException
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void check_ForPutWithNonNullIndex_ShouldDoNothing() { // 测试方法：验证当Put操作包含非null值的索引列时，应该正常执行不抛出异常
    // Arrange // 准备阶段：创建测试数据
    Put put = // 创建一个Put操作对象
        Put.newBuilder()
            .table(TABLE_NAME) // 设置表名
            .partitionKey(Key.ofInt(PKEY1, 0)) // 设置分区键p1的值为0
            .clusteringKey(Key.ofInt(CKEY1, 0)) // 设置聚类键c1的值为0
            .intValue(COL1, 1) // 设置索引列v1的值为1，这是合法的
            .build(); // 构建Put对象

    // Act Assert // 执行和断言阶段：验证操作检查器正常执行
    assertThatCode(() -> operationChecker.check(put)).doesNotThrowAnyException(); // 断言调用check方法时不会抛出任何异常
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void check_ForPutWithoutSettingIndex_ShouldDoNothing() { // 测试方法：验证当Put操作不设置索引列时，应该正常执行不抛出异常
    // Arrange // 准备阶段：创建测试数据
    Put put = // 创建一个Put操作对象
        Put.newBuilder()
            .table(TABLE_NAME) // 设置表名
            .partitionKey(Key.ofInt(PKEY1, 0)) // 设置分区键p1的值为0
            .clusteringKey(Key.ofInt(CKEY1, 0)) // 设置聚类键c1的值为0
            .build(); // 构建Put对象，不设置索引列v1

    // Act Assert // 执行和断言阶段：验证操作检查器正常执行
    assertThatCode(() -> operationChecker.check(put)).doesNotThrowAnyException(); // 断言调用check方法时不会抛出任何异常
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void check_ForPutWithEmptyTextValueIndex_ShouldThrowIllegalArgumentException() { // 测试方法：验证当Put操作的TEXT类型索引列包含空字符串时，应该抛出IllegalArgumentException异常
    // Arrange // 准备阶段：创建测试数据
    Put put = // 创建一个Put操作对象
        Put.newBuilder()
            .namespace(NAMESPACE_NAME) // 设置命名空间名称
            .table(TABLE_NAME) // 设置表名
            .partitionKey(Key.ofInt(PKEY1, 0)) // 设置分区键p1的值为0
            .clusteringKey(Key.ofInt(CKEY1, 0)) // 设置聚类键c1的值为0
            .textValue(COL3, "") // 设置TEXT类型索引列v3的值为空字符串，这是非法的
            .build(); // 构建Put对象

    // Act Assert // 执行和断言阶段：验证操作检查器是否抛出异常
    assertThatThrownBy(() -> operationChecker.check(put)) // 断言调用check方法时会抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型为IllegalArgumentException
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void check_ForPutWithEmptyBlobValueIndex_ShouldThrowIllegalArgumentException() { // 测试方法：验证当Put操作的BLOB类型索引列包含空字节数组时，应该抛出IllegalArgumentException异常
    // Arrange // 准备阶段：创建测试数据
    Put put = // 创建一个Put操作对象
        Put.newBuilder()
            .namespace(NAMESPACE_NAME) // 设置命名空间名称
            .table(TABLE_NAME) // 设置表名
            .partitionKey(Key.ofInt(PKEY1, 0)) // 设置分区键p1的值为0
            .clusteringKey(Key.ofInt(CKEY1, 0)) // 设置聚类键c1的值为0
            .blobValue(COL4, new byte[0]) // 设置BLOB类型索引列v4的值为空字节数组，这是非法的
            .build(); // 构建Put对象

    // Act Assert // 执行和断言阶段：验证操作检查器是否抛出异常
    assertThatThrownBy(() -> operationChecker.check(put)) // 断言调用check方法时会抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型为IllegalArgumentException
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void check_ForMutationsWithPutWithNullIndex_ShouldThrowIllegalArgumentException() { // 测试方法：验证当批量变更操作中包含null值索引列的Put时，应该抛出IllegalArgumentException异常
    // Arrange // 准备阶段：创建测试数据
    Put putWithNullIndex = // 创建一个包含null值索引列的Put操作对象
        Put.newBuilder()
            .namespace(NAMESPACE_NAME) // 设置命名空间名称
            .table(TABLE_NAME) // 设置表名
            .partitionKey(Key.ofInt(PKEY1, 0)) // 设置分区键p1的值为0
            .clusteringKey(Key.ofInt(CKEY1, 0)) // 设置聚类键c1的值为0
            .intValue(COL1, null) // 设置索引列v1的值为null，这是非法的
            .build(); // 构建Put对象
    Put put = // 创建一个正常的Put操作对象
        Put.newBuilder()
            .namespace(NAMESPACE_NAME) // 设置命名空间名称
            .table(TABLE_NAME) // 设置表名
            .partitionKey(Key.ofInt(PKEY1, 0)) // 设置分区键p1的值为0
            .clusteringKey(Key.ofInt(CKEY1, 1)) // 设置聚类键c1的值为1
            .intValue(COL1, 1) // 设置索引列v1的值为1
            .build(); // 构建Put对象

    // Act Assert // 执行和断言阶段：验证操作检查器是否抛出异常
    assertThatThrownBy(() -> operationChecker.check(Arrays.asList(putWithNullIndex, put))) // 断言调用check方法检查批量操作时会抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型为IllegalArgumentException
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void check_ForMutationsWithPutWithNonNullIndex_ShouldDoNothing() { // 测试方法：验证当批量变更操作中所有Put都包含非null值索引列时，应该正常执行不抛出异常
    // Arrange // 准备阶段：创建测试数据
    Put putWithNonNullIndex = // 创建一个包含非null值索引列的Put操作对象
        Put.newBuilder()
            .namespace(NAMESPACE_NAME) // 设置命名空间名称
            .table(TABLE_NAME) // 设置表名
            .partitionKey(Key.ofInt(PKEY1, 0)) // 设置分区键p1的值为0
            .clusteringKey(Key.ofInt(CKEY1, 0)) // 设置聚类键c1的值为0
            .intValue(COL1, 1) // 设置索引列v1的值为1
            .build(); // 构建Put对象
    Put put = // 创建另一个包含非null值索引列的Put操作对象
        Put.newBuilder()
            .namespace(NAMESPACE_NAME) // 设置命名空间名称
            .table(TABLE_NAME) // 设置表名
            .partitionKey(Key.ofInt(PKEY1, 0)) // 设置分区键p1的值为0
            .clusteringKey(Key.ofInt(CKEY1, 1)) // 设置聚类键c1的值为1
            .intValue(COL1, 1) // 设置索引列v1的值为1
            .build(); // 构建Put对象

    // Act Assert // 执行和断言阶段：验证操作检查器正常执行
    assertThatCode(() -> operationChecker.check(Arrays.asList(putWithNonNullIndex, put))) // 断言调用check方法检查批量操作时不会抛出任何异常
        .doesNotThrowAnyException(); // 确认不抛出异常
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void check_ForMutationsWithPutWithoutSettingIndex_ShouldDoNothing() { // 测试方法：验证当批量变更操作中所有Put都不设置索引列时，应该正常执行不抛出异常
    // Arrange // 准备阶段：创建测试数据
    Put putWithoutSettingIndex = // 创建一个不设置索引列的Put操作对象
        Put.newBuilder()
            .namespace(NAMESPACE_NAME) // 设置命名空间名称
            .table(TABLE_NAME) // 设置表名
            .partitionKey(Key.ofInt(PKEY1, 0)) // 设置分区键p1的值为0
            .clusteringKey(Key.ofInt(CKEY1, 0)) // 设置聚类键c1的值为0
            .build(); // 构建Put对象，不设置索引列
    Put put = // 创建另一个设置索引列的Put操作对象
        Put.newBuilder()
            .namespace(NAMESPACE_NAME) // 设置命名空间名称
            .table(TABLE_NAME) // 设置表名
            .partitionKey(Key.ofInt(PKEY1, 0)) // 设置分区键p1的值为0
            .clusteringKey(Key.ofInt(CKEY1, 1)) // 设置聚类键c1的值为1
            .intValue(COL1, 1) // 设置索引列v1的值为1
            .build(); // 构建Put对象

    // Act Assert // 执行和断言阶段：验证操作检查器正常执行
    assertThatCode(() -> operationChecker.check(Arrays.asList(putWithoutSettingIndex, put))) // 断言调用check方法检查批量操作时不会抛出任何异常
        .doesNotThrowAnyException(); // 确认不抛出异常
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void check_ForPutWithCondition_ShouldBehaveProperly() { // 测试方法：验证带条件的Put操作的各种场景，包括合法和非法条件
    // Arrange // 准备阶段：无需额外的准备，测试数据在断言中构建

    // Act Assert // 执行和断言阶段：验证各种条件下的行为
    assertThatCode(() -> operationChecker.check(buildPutWithCondition(putIfExists()))) // 验证putIfExists条件是合法的
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode(() -> operationChecker.check(buildPutWithCondition(putIfNotExists()))) // 验证putIfNotExists条件是合法的
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode( // 验证INT类型列的等于条件是合法的
            () ->
                operationChecker.check(
                    buildPutWithCondition(putIf(column(COL1).isEqualToInt(1)).build()))) // 构建包含等于条件的Put
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode( // 验证INT类型列的大于等于条件是合法的
            () ->
                operationChecker.check(
                    buildPutWithCondition(
                        putIf(column(COL1).isGreaterThanOrEqualToInt(1)).build()))) // 构建包含大于等于条件的Put
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode( // 验证INT类型列的null条件是合法的
            () ->
                operationChecker.check(
                    buildPutWithCondition(putIf(column(COL1).isNullInt()).build()))) // 构建包含null条件的Put
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode( // 验证BOOLEAN类型列的等于条件是合法的
            () ->
                operationChecker.check(
                    buildPutWithCondition(putIf(column(COL2).isEqualToBoolean(true)).build()))) // 构建包含等于条件的Put
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode( // 验证BOOLEAN类型列的不等于条件是合法的
            () ->
                operationChecker.check(
                    buildPutWithCondition(putIf(column(COL2).isNotEqualToBoolean(true)).build()))) // 构建包含不等于条件的Put
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode( // 验证BOOLEAN类型列的null条件是合法的
            () ->
                operationChecker.check(
                    buildPutWithCondition(putIf(column(COL2).isNullBoolean()).build()))) // 构建包含null条件的Put
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode( // 验证BOOLEAN类型列的非null条件是合法的
            () ->
                operationChecker.check(
                    buildPutWithCondition(putIf(column(COL2).isNotNullBoolean()).build()))) // 构建包含非null条件的Put
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatThrownBy( // 验证BOOLEAN类型列的大于条件是非法的
            () ->
                operationChecker.check(
                    buildPutWithCondition(putIf(column(COL2).isGreaterThanBoolean(false)).build()))) // 构建包含大于条件的Put
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出IllegalArgumentException异常
    assertThatThrownBy( // 验证BOOLEAN类型列的小于等于条件是非法的
            () ->
                operationChecker.check(
                    buildPutWithCondition(
                        putIf(column(COL2).isLessThanOrEqualToBoolean(true)).build()))) // 构建包含小于等于条件的Put
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出IllegalArgumentException异常
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void check_ForDeleteWithCondition_ShouldBehaveProperly() { // 测试方法：验证带条件的Delete操作的各种场景，包括合法和非法条件
    // Arrange // 准备阶段：无需额外的准备，测试数据在断言中构建

    // Act Assert // 执行和断言阶段：验证各种条件下的行为
    assertThatCode(() -> operationChecker.check(buildDeleteWithCondition(deleteIfExists()))) // 验证deleteIfExists条件是合法的
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode( // 验证INT类型列的等于条件是合法的
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(deleteIf(column(COL1).isEqualToInt(1)).build()))) // 构建包含等于条件的Delete
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode( // 验证INT类型列的大于等于条件是合法的
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(
                        deleteIf(column(COL1).isGreaterThanOrEqualToInt(1)).build()))) // 构建包含大于等于条件的Delete
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode( // 验证INT类型列的null条件是合法的
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(deleteIf(column(COL1).isNullInt()).build()))) // 构建包含null条件的Delete
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode( // 验证BOOLEAN类型列的等于条件是合法的
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(
                        deleteIf(column(COL2).isEqualToBoolean(true)).build()))) // 构建包含等于条件的Delete
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode( // 验证BOOLEAN类型列的不等于条件是合法的
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(
                        deleteIf(column(COL2).isNotEqualToBoolean(true)).build()))) // 构建包含不等于条件的Delete
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode( // 验证BOOLEAN类型列的null条件是合法的
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(deleteIf(column(COL2).isNullBoolean()).build()))) // 构建包含null条件的Delete
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode( // 验证BOOLEAN类型列的非null条件是合法的
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(deleteIf(column(COL2).isNotNullBoolean()).build()))) // 构建包含非null条件的Delete
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatThrownBy( // 验证BOOLEAN类型列的大于条件是非法的
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(
                        deleteIf(column(COL2).isGreaterThanBoolean(false)).build()))) // 构建包含大于条件的Delete
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出IllegalArgumentException异常
    assertThatThrownBy( // 验证BOOLEAN类型列的小于等于条件是非法的
            () ->
                operationChecker.check(
                    buildDeleteWithCondition(
                        deleteIf(column(COL2).isLessThanOrEqualToBoolean(true)).build()))) // 构建包含小于等于条件的Delete
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出IllegalArgumentException异常
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void check_ForMutationsWithPutWithCondition_ShouldBehaveProperly() { // 测试方法：验证批量变更操作中带条件的Put操作的各种场景
    // Arrange // 准备阶段：创建测试数据
    Put put = // 创建一个正常的Put操作对象
        Put.newBuilder()
            .namespace(NAMESPACE_NAME) // 设置命名空间名称
            .table(TABLE_NAME) // 设置表名
            .partitionKey(Key.ofInt(PKEY1, 0)) // 设置分区键p1的值为0
            .clusteringKey(Key.ofInt(CKEY1, 1)) // 设置聚类键c1的值为1
            .intValue(COL1, 1) // 设置索引列v1的值为1
            .build(); // 构建Put对象

    // Act Assert // 执行和断言阶段：验证各种条件下的批量操作行为
    assertThatCode( // 验证批量操作中包含带putIfExists条件的Put是合法的
            () -> operationChecker.check(Arrays.asList(buildPutWithCondition(putIfExists()), put))) // 构建批量操作列表
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode( // 验证批量操作中包含带putIfNotExists条件的Put是合法的
            () ->
                operationChecker.check(Arrays.asList(buildPutWithCondition(putIfNotExists()), put))) // 构建批量操作列表
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode( // 验证批量操作中包含带INT类型等于条件的Put是合法的
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(putIf(column(COL1).isEqualToInt(1)).build()), put))) // 构建批量操作列表
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode( // 验证批量操作中包含带INT类型大于等于条件的Put是合法的
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(
                            putIf(column(COL1).isGreaterThanOrEqualToInt(1)).build()),
                        put))) // 构建批量操作列表
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode( // 验证批量操作中包含带INT类型null条件的Put是合法的
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(putIf(column(COL1).isNullInt()).build()), put))) // 构建批量操作列表
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode( // 验证批量操作中包含带BOOLEAN类型等于条件的Put是合法的
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(putIf(column(COL2).isEqualToBoolean(true)).build()),
                        put))) // 构建批量操作列表
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode( // 验证批量操作中包含带BOOLEAN类型不等于条件的Put是合法的
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(
                            putIf(column(COL2).isNotEqualToBoolean(true)).build()),
                        put))) // 构建批量操作列表
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode( // 验证批量操作中包含带BOOLEAN类型null条件的Put是合法的
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(putIf(column(COL2).isNullBoolean()).build()), put))) // 构建批量操作列表
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode( // 验证批量操作中包含带BOOLEAN类型非null条件的Put是合法的
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(putIf(column(COL2).isNotNullBoolean()).build()),
                        put))) // 构建批量操作列表
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatThrownBy( // 验证批量操作中包含带BOOLEAN类型大于条件的Put是非法的
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(
                            putIf(column(COL2).isGreaterThanBoolean(false)).build()),
                        put))) // 构建批量操作列表
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出IllegalArgumentException异常
    assertThatThrownBy( // 验证批量操作中包含带BOOLEAN类型小于等于条件的Put是非法的
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildPutWithCondition(
                            putIf(column(COL2).isLessThanOrEqualToBoolean(true)).build()),
                        put))) // 构建批量操作列表
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出IllegalArgumentException异常
  }

  @Test // JUnit5注解，标记这是一个测试方法
  public void check_ForMutationsWithDeleteWithCondition_ShouldBehaveProperly() { // 测试方法：验证批量变更操作中带条件的Delete操作的各种场景
    // Arrange // 准备阶段：创建测试数据
    Delete delete = // 创建一个正常的Delete操作对象
        Delete.newBuilder()
            .namespace(NAMESPACE_NAME) // 设置命名空间名称
            .table(TABLE_NAME) // 设置表名
            .partitionKey(Key.ofInt(PKEY1, 0)) // 设置分区键p1的值为0
            .clusteringKey(Key.ofInt(CKEY1, 1)) // 设置聚类键c1的值为1
            .build(); // 构建Delete对象

    // Act Assert // 执行和断言阶段：验证各种条件下的批量操作行为
    assertThatCode( // 验证批量操作中包含带deleteIfExists条件的Delete是合法的
            () ->
                operationChecker.check(
                    Arrays.asList(buildDeleteWithCondition(deleteIfExists()), delete))) // 构建批量操作列表
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode( // 验证批量操作中包含带INT类型等于条件的Delete是合法的
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(deleteIf(column(COL1).isEqualToInt(1)).build()),
                        delete))) // 构建批量操作列表
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode( // 验证批量操作中包含带INT类型大于等于条件的Delete是合法的
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(
                            deleteIf(column(COL1).isGreaterThanOrEqualToInt(1)).build()),
                        delete))) // 构建批量操作列表
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode( // 验证批量操作中包含带INT类型null条件的Delete是合法的
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(deleteIf(column(COL1).isNullInt()).build()),
                        delete))) // 构建批量操作列表
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode( // 验证批量操作中包含带BOOLEAN类型等于条件的Delete是合法的
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(
                            deleteIf(column(COL2).isEqualToBoolean(true)).build()),
                        delete))) // 构建批量操作列表
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode( // 验证批量操作中包含带BOOLEAN类型不等于条件的Delete是合法的
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(
                            deleteIf(column(COL2).isNotEqualToBoolean(true)).build()),
                        delete))) // 构建批量操作列表
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode( // 验证批量操作中包含带BOOLEAN类型null条件的Delete是合法的
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(deleteIf(column(COL2).isNullBoolean()).build()),
                        delete))) // 构建批量操作列表
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatCode( // 验证批量操作中包含带BOOLEAN类型非null条件的Delete是合法的
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(deleteIf(column(COL2).isNotNullBoolean()).build()),
                        delete))) // 构建批量操作列表
        .doesNotThrowAnyException(); // 确认不抛出异常
    assertThatThrownBy( // 验证批量操作中包含带BOOLEAN类型大于条件的Delete是非法的
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(
                            deleteIf(column(COL2).isGreaterThanBoolean(false)).build()),
                        delete))) // 构建批量操作列表
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出IllegalArgumentException异常
    assertThatThrownBy( // 验证批量操作中包含带BOOLEAN类型小于等于条件的Delete是非法的
            () ->
                operationChecker.check(
                    Arrays.asList(
                        buildDeleteWithCondition(
                            deleteIf(column(COL2).isLessThanOrEqualToBoolean(true)).build()),
                        delete))) // 构建批量操作列表
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出IllegalArgumentException异常
  }

  private Put buildPutWithCondition(MutationCondition condition) { // 辅助方法：构建带条件的Put操作对象
    return Put.newBuilder() // 创建Put构建器
        .namespace(NAMESPACE_NAME) // 设置命名空间名称
        .table(TABLE_NAME) // 设置表名
        .partitionKey(Key.ofInt(PKEY1, 0)) // 设置分区键p1的值为0
        .clusteringKey(Key.ofInt(CKEY1, 1)) // 设置聚类键c1的值为1
        .intValue(COL1, 1) // 设置索引列v1的值为1
        .condition(condition) // 设置变更条件
        .build(); // 构建Put对象
  }

  private Delete buildDeleteWithCondition(MutationCondition condition) { // 辅助方法：构建带条件的Delete操作对象
    return Delete.newBuilder() // 创建Delete构建器
        .namespace(NAMESPACE_NAME) // 设置命名空间名称
        .table(TABLE_NAME) // 设置表名
        .partitionKey(Key.ofInt(PKEY1, 0)) // 设置分区键p1的值为0
        .clusteringKey(Key.ofInt(CKEY1, 1)) // 设置聚类键c1的值为1
        .condition(condition) // 设置变更条件
        .build(); // 构建Delete对象
  }
}