package com.scalar.db.transaction.consensuscommit; // SnapshotTest类的包声明，位于consensuscommit事务模块下

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态断言方法
import static org.assertj.core.api.Assertions.assertThatCode; // 导入AssertJ的代码执行断言方法
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ的异常断言方法
import static org.assertj.core.api.Assertions.catchThrowable; // 导入AssertJ的异常捕获方法
import static org.mockito.ArgumentMatchers.any; // 导入Mockito的任意参数匹配器
import static org.mockito.Mockito.doNothing; // 导入Mockito的doNothing行为设置方法
import static org.mockito.Mockito.mock; // 导入Mockito的mock对象创建方法
import static org.mockito.Mockito.spy; // 导入Mockito的spy对象创建方法
import static org.mockito.Mockito.verify; // 导入Mockito的行为验证方法
import static org.mockito.Mockito.when; // 导入Mockito的when行为设置方法

import com.google.common.collect.ImmutableMap; // 导入Google Guava的不可变Map类
import com.google.common.collect.ImmutableSet; // 导入Google Guava的不可变Set类
import com.google.common.collect.Maps; // 导入Google Guava的Maps工具类
import com.scalar.db.api.ConditionBuilder; // 导入条件构建器API
import com.scalar.db.api.ConditionSetBuilder; // 导入条件集合构建器API
import com.scalar.db.api.ConditionalExpression; // 导入条件表达式API
import com.scalar.db.api.Consistency; // 导入一致性级别枚举
import com.scalar.db.api.Delete; // 导入删除操作API
import com.scalar.db.api.DistributedStorage; // 导入分布式存储接口
import com.scalar.db.api.Get; // 导入获取操作API
import com.scalar.db.api.Put; // 导入插入操作API
import com.scalar.db.api.Result; // 导入查询结果接口
import com.scalar.db.api.Scan; // 导入扫描操作API
import com.scalar.db.api.ScanAll; // 导入全表扫描操作API
import com.scalar.db.api.Scanner; // 导入扫描器接口
import com.scalar.db.api.TableMetadata; // 导入表元数据接口
import com.scalar.db.common.ResultImpl; // 导入结果实现类
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常
import com.scalar.db.exception.transaction.CrudException; // 导入CRUD操作异常
import com.scalar.db.exception.transaction.ValidationConflictException; // 导入验证冲突异常
import com.scalar.db.io.Column; // 导入列抽象类
import com.scalar.db.io.DataType; // 导入数据类型枚举
import com.scalar.db.io.IntColumn; // 导入整数列类
import com.scalar.db.io.Key; // 导入键类
import com.scalar.db.io.TextColumn; // 导入文本列类
import java.util.ArrayList; // 导入ArrayList集合类
import java.util.Arrays; // 导入Arrays工具类
import java.util.Collections; // 导入Collections工具类
import java.util.HashMap; // 导入HashMap集合类
import java.util.HashSet; // 导入HashSet集合类
import java.util.Iterator; // 导入迭代器接口
import java.util.LinkedHashMap; // 导入LinkedHashMap集合类
import java.util.List; // 导入List接口
import java.util.Map; // 导入Map接口
import java.util.Optional; // 导入Optional容器类
import java.util.concurrent.ConcurrentHashMap; // 导入线程安全的ConcurrentHashMap
import java.util.concurrent.ConcurrentMap; // 导入线程安全的ConcurrentMap接口
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解
import org.mockito.Mock; // 导入Mockito的Mock注解
import org.mockito.MockitoAnnotations; // 导入Mockito的注解初始化类

public class SnapshotTest { // Snapshot测试类，用于测试Snapshot类的各种功能和边界情况
  private static final String ANY_NAMESPACE_NAME = "namespace"; // 定义测试用的命名空间常量
  private static final String ANY_NAMESPACE_NAME_2 = "namespace2"; // 定义第二个测试用的命名空间常量
  private static final String ANY_TABLE_NAME = "table"; // 定义测试用的表名常量
  private static final String ANY_TABLE_NAME_2 = "table2"; // 定义第二个测试用的表名常量
  private static final String ANY_ID = "id"; // 定义测试用的ID常量
  private static final String ANY_NAME_1 = "name1"; // 定义第一个列名常量
  private static final String ANY_NAME_2 = "name2"; // 定义第二个列名常量
  private static final String ANY_NAME_3 = "name3"; // 定义第三个列名常量
  private static final String ANY_NAME_4 = "name4"; // 定义第四个列名常量
  private static final String ANY_NAME_5 = "name5"; // 定义第五个列名常量
  private static final String ANY_NAME_6 = "name6"; // 定义第六个列名常量
  private static final String ANY_NAME_7 = "name7"; // 定义第七个列名常量
  private static final String ANY_NAME_8 = "name8"; // 定义第八个列名常量
  private static final String ANY_TEXT_1 = "text1"; // 定义第一个文本值常量
  private static final String ANY_TEXT_2 = "text2"; // 定义第二个文本值常量
  private static final String ANY_TEXT_3 = "text3"; // 定义第三个文本值常量
  private static final String ANY_TEXT_4 = "text4"; // 定义第四个文本值常量
  private static final String ANY_TEXT_5 = "text5"; // 定义第五个文本值常量
  private static final String ANY_TEXT_6 = "text6"; // 定义第六个文本值常量
  private static final int ANY_INT_0 = 0; // 定义第一个整数值常量
  private static final int ANY_INT_1 = 1; // 定义第二个整数值常量
  private static final int ANY_INT_2 = 2; // 定义第三个整数值常量

  private static final TableMetadata TABLE_METADATA = // 定义测试用的表元数据常量，包含分区键、聚类键和二级索引
      ConsensusCommitUtils.buildTransactionTableMetadata( // 使用ConsensusCommitUtils构建事务表元数据
          TableMetadata.newBuilder() // 创建表元数据构建器
              .addColumn(ANY_NAME_1, DataType.TEXT) // 添加第一个文本列
              .addColumn(ANY_NAME_2, DataType.TEXT) // 添加第二个文本列
              .addColumn(ANY_NAME_3, DataType.TEXT) // 添加第三个文本列
              .addColumn(ANY_NAME_4, DataType.TEXT) // 添加第四个文本列
              .addPartitionKey(ANY_NAME_1) // 设置第一个列为分区键
              .addClusteringKey(ANY_NAME_2) // 设置第二个列为聚类键
              .addSecondaryIndex(ANY_NAME_4) // 设置第四个列为二级索引
              .build()); // 构建表元数据对象

  private Snapshot snapshot; // 声明被测试的Snapshot对象
  private ConcurrentMap<Snapshot.Key, Optional<TransactionResult>> readSet; // 声明读集，用于存储读取的键值对
  private ConcurrentMap<Get, Optional<TransactionResult>> getSet; // 声明Get集合，用于存储Get操作的结果
  private Map<Scan, LinkedHashMap<Snapshot.Key, TransactionResult>> scanSet; // 声明扫描集合，用于存储Scan操作的结果
  private Map<Snapshot.Key, Put> writeSet; // 声明写集，用于存储Put操作
  private Map<Snapshot.Key, Delete> deleteSet; // 声明删除集，用于存储Delete操作
  private List<Snapshot.ScannerInfo> scannerSet; // 声明扫描器集合，用于存储扫描器信息

  @Mock private ConsensusCommitConfig config; // Mock的ConsensusCommit配置对象
  @Mock private PrepareMutationComposer prepareComposer; // Mock的准备阶段变更组合器
  @Mock private CommitMutationComposer commitComposer; // Mock的提交阶段变更组合器
  @Mock private RollbackMutationComposer rollbackComposer; // Mock的回滚阶段变更组合器
  @Mock private TransactionTableMetadataManager tableMetadataManager; // Mock的事务表元数据管理器

  @BeforeEach // 在每个测试方法执行前执行初始化
  public void setUp() throws Exception { // 设置测试环境的方法
    MockitoAnnotations.openMocks(this).close(); // 初始化Mock注解

    // Arrange // 准备测试数据
    when(tableMetadataManager.getTransactionTableMetadata(any())) // Mock getTransactionTableMetadata方法
        .thenReturn(new TransactionTableMetadata(TABLE_METADATA)); // 返回事务表元数据
    when(tableMetadataManager.getTransactionTableMetadata(any(), any())) // Mock getTransactionTableMetadata重载方法
        .thenReturn(new TransactionTableMetadata(TABLE_METADATA)); // 返回事务表元数据
  }

  private Snapshot prepareSnapshot(Isolation isolation) { // 准备Snapshot对象的辅助方法
    readSet = new ConcurrentHashMap<>(); // 初始化读集为并发HashMap
    getSet = new ConcurrentHashMap<>(); // 初始化Get集合为并发HashMap
    scanSet = new HashMap<>(); // 初始化扫描集合为普通HashMap
    writeSet = new HashMap<>(); // 初始化写集为普通HashMap
    deleteSet = new HashMap<>(); // 初始化删除集为普通HashMap
    scannerSet = new ArrayList<>(); // 初始化扫描器集合为ArrayList

    return spy( // 创建Snapshot的spy对象，用于测试
        new Snapshot( // 创建新的Snapshot实例
            ANY_ID, // 事务ID
            isolation, // 隔离级别
            tableMetadataManager, // 表元数据管理器
            new ParallelExecutor(config), // 并行执行器
            readSet, // 读集
            getSet, // Get集合
            scanSet, // 扫描集合
            writeSet, // 写集
            deleteSet, // 删除集
            scannerSet)); // 扫描器集合
  }

  private TransactionResult prepareResult(String txId) { // 准备事务结果的辅助方法
    return prepareResult(txId, ANY_TEXT_1, ANY_TEXT_2); // 调用重载方法
  }

  private TransactionResult prepareResult( // 准备事务结果的重载方法
      String txId, String partitionKeyColumnValue, String clusteringKeyColumnValue) { // 参数包括事务ID、分区键值和聚类键值
    ImmutableMap<String, Column<?>> columns = // 构建不可变的列映射
        ImmutableMap.<String, Column<?>>builder() // 创建不可变Map构建器
            .put(ANY_NAME_1, TextColumn.of(ANY_NAME_1, partitionKeyColumnValue)) // 添加分区键列
            .put(ANY_NAME_2, TextColumn.of(ANY_NAME_2, clusteringKeyColumnValue)) // 添加聚类键列
            .put(ANY_NAME_3, TextColumn.of(ANY_NAME_3, ANY_TEXT_3)) // 添加第三列
            .put(ANY_NAME_4, TextColumn.of(ANY_NAME_4, ANY_TEXT_4)) // 添加第四列
            .put(Attribute.ID, TextColumn.of(Attribute.ID, txId)) // 添加事务ID属性列
            .build(); // 构建不可变Map
    return new TransactionResult(new ResultImpl(columns, TABLE_METADATA)); // 返回事务结果对象
  }

  private TransactionResult prepareResultWithNullMetadata() { // 准备空元数据事务结果的辅助方法
    ImmutableMap<String, Column<?>> columns = // 构建不可变的列映射
        ImmutableMap.<String, Column<?>>builder() // 创建不可变Map构建器
            .put(ANY_NAME_1, TextColumn.of(ANY_NAME_1, ANY_TEXT_1)) // 添加第一列
            .put(ANY_NAME_2, TextColumn.of(ANY_NAME_2, ANY_TEXT_2)) // 添加第二列
            .put(ANY_NAME_3, TextColumn.of(ANY_NAME_3, ANY_TEXT_3)) // 添加第三列
            .put(ANY_NAME_4, TextColumn.of(ANY_NAME_4, ANY_TEXT_4)) // 添加第四列
            .put(Attribute.ID, TextColumn.ofNull(Attribute.ID)) // 添加空的事务ID属性列
            .build(); // 构建不可变Map
    return new TransactionResult(new ResultImpl(columns, TABLE_METADATA)); // 返回事务结果对象
  }

  private Get prepareGet() { // 准备Get操作的辅助方法
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键
    return Get.newBuilder() // 创建Get构建器
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .build(); // 构建Get对象
  }

  private Get prepareAnotherGet() { // 准备另一个Get操作的辅助方法
    Key partitionKey = Key.ofText(ANY_NAME_5, ANY_TEXT_5); // 创建不同的分区键
    Key clusteringKey = Key.ofText(ANY_NAME_6, ANY_TEXT_6); // 创建不同的聚类键
    return Get.newBuilder() // 创建Get构建器
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .build(); // 构建Get对象
  }

  private Get prepareGetWithIndex() { // 准备使用索引的Get操作的辅助方法
    Key indexKey = Key.ofText(ANY_NAME_4, ANY_TEXT_1); // 创建索引键
    return Get.newBuilder() // 创建Get构建器
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .indexKey(indexKey) // 设置索引键
        .build(); // 构建Get对象
  }

  private Scan prepareScan() { // 准备Scan操作的辅助方法
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键
    return Scan.newBuilder() // 创建Scan构建器
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .start(clusteringKey) // 设置起始聚类键
        .build(); // 构建Scan对象
  }

  private Scan prepareScanWithLimit(int limit) { // 准备带限制的Scan操作的辅助方法
    return Scan.newBuilder() // 创建Scan构建器
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
        .limit(limit) // 设置返回结果数量限制
        .build(); // 构建Scan对象
  }

  private Scan prepareScanWithIndex() { // 准备使用索引的Scan操作的辅助方法
    Key indexKey = Key.ofText(ANY_NAME_4, ANY_TEXT_1); // 创建索引键
    return Scan.newBuilder() // 创建Scan构建器
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .indexKey(indexKey) // 设置索引键
        .build(); // 构建Scan对象
  }

  private Scan prepareCrossPartitionScan() { // 准备跨分区扫描的辅助方法
    return prepareCrossPartitionScan(ANY_NAMESPACE_NAME, ANY_TABLE_NAME); // 调用重载方法
  }

  private Scan prepareCrossPartitionScan(String namespace, String table) { // 准备跨分区扫描的重载方法
    return Scan.newBuilder() // 创建Scan构建器
        .namespace(namespace) // 设置命名空间
        .table(table) // 设置表名
        .all() // 设置为全表扫描
        .where(ConditionBuilder.column(ANY_NAME_1).isEqualToText(ANY_TEXT_1)) // 设置条件
        .build(); // 构建Scan对象
  }

  private Put preparePut() { // 准备Put操作的辅助方法
    return preparePut(ANY_TEXT_1, ANY_TEXT_2); // 调用重载方法
  }

  private Put preparePut(String partitionKeyColumnValue, String clusteringKeyColumnValue) { // 准备Put操作的重载方法
    return Put.newBuilder() // 创建Put构建器
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(Key.ofText(ANY_NAME_1, partitionKeyColumnValue)) // 设置分区键
        .clusteringKey(Key.ofText(ANY_NAME_2, clusteringKeyColumnValue)) // 设置聚类键
        .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置第三列的文本值
        .textValue(ANY_NAME_4, ANY_TEXT_4) // 设置第四列的文本值
        .build(); // 构建Put对象
  }

  private Put preparePutWithPartitionKeyOnly() { // 准备只有分区键的Put操作的辅助方法
    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键
    return Put.newBuilder() // 创建Put构建器
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置第三列的文本值
        .textValue(ANY_NAME_4, ANY_TEXT_4) // 设置第四列的文本值
        .build(); // 构建Put对象
  }

  private Put preparePutWithIntColumns() { // 准备包含整数列的Put操作的辅助方法
    return Put.newBuilder() // 创建Put构建器
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(Key.ofInt(ANY_NAME_1, ANY_INT_1)) // 设置整数类型的分区键
        .value(IntColumn.of(ANY_NAME_2, ANY_INT_1)) // 添加第二列的整数值
        .value(IntColumn.of(ANY_NAME_3, ANY_INT_1)) // 添加第三列的整数值
        .value(IntColumn.of(ANY_NAME_4, ANY_INT_1)) // 添加第四列的整数值
        .value(IntColumn.of(ANY_NAME_5, ANY_INT_1)) // 添加第五列的整数值
        .value(IntColumn.of(ANY_NAME_6, ANY_INT_1)) // 添加第六列的整数值
        .value(IntColumn.of(ANY_NAME_7, ANY_INT_1)) // 添加第七列的整数值
        .value(IntColumn.ofNull(ANY_NAME_8)) // 添加第八列的空整数值
        .build(); // 构建Put对象
  }

  private Put preparePutForMergeTest() { // 准备用于合并测试的Put操作的辅助方法
    return Put.newBuilder() // 创建Put构建器
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
        .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
        .textValue(ANY_NAME_3, ANY_TEXT_5) // 设置第三列的文本值为不同的值
        .textValue(ANY_NAME_4, null) // 设置第四列的文本值为空
        .build(); // 构建Put对象
  }

  private Delete prepareDelete() { // 准备Delete操作的辅助方法
    return prepareDelete(ANY_TEXT_1, ANY_TEXT_2); // 调用重载方法
  }

  private Delete prepareDelete(String partitionKeyColumnValue, String clusteringKeyColumnValue) { // 准备Delete操作的重载方法
    return Delete.newBuilder() // 创建Delete构建器
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(Key.ofText(ANY_NAME_1, partitionKeyColumnValue)) // 设置分区键
        .clusteringKey(Key.ofText(ANY_NAME_2, clusteringKeyColumnValue)) // 设置聚类键
        .build(); // 构建Delete对象
  }

  private Delete prepareAnotherDelete() { // 准备另一个Delete操作的辅助方法
    Key partitionKey = Key.ofText(ANY_NAME_5, ANY_TEXT_5); // 创建不同的分区键
    Key clusteringKey = Key.ofText(ANY_NAME_6, ANY_TEXT_6); // 创建不同的聚类键
    return Delete.newBuilder() // 创建Delete构建器
        .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
        .table(ANY_TABLE_NAME) // 设置表名
        .partitionKey(partitionKey) // 设置分区键
        .clusteringKey(clusteringKey) // 设置聚类键
        .build(); // 构建Delete对象
  }

  private void configureBehavior() throws ExecutionException { // 配置Mock行为的辅助方法
    doNothing().when(prepareComposer).add(any(Put.class), any(TransactionResult.class)); // Mock prepareComposer的add方法
    doNothing().when(prepareComposer).add(any(Delete.class), any(TransactionResult.class)); // Mock prepareComposer的add方法
    doNothing().when(commitComposer).add(any(Put.class), any(TransactionResult.class)); // Mock commitComposer的add方法
    doNothing().when(commitComposer).add(any(Delete.class), any(TransactionResult.class)); // Mock commitComposer的add方法
    doNothing().when(rollbackComposer).add(any(Put.class), any(TransactionResult.class)); // Mock rollbackComposer的add方法
    doNothing().when(rollbackComposer).add(any(Delete.class), any(TransactionResult.class)); // Mock rollbackComposer的add方法
  }

  @Test // 测试注解，标记这是一个测试方法
  public void putIntoReadSet_ResultGiven_ShouldHoldWhatsGivenInReadSet() { // 测试向读集添加结果的功能
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象，使用快照隔离级别
    Snapshot.Key key = new Snapshot.Key(prepareGet()); // 创建快照键
    TransactionResult result = prepareResult(ANY_ID); // 准备事务结果

    // Act // 执行被测试的操作
    snapshot.putIntoReadSet(key, Optional.of(result)); // 将结果添加到读集

    // Assert // 验证结果
    assertThat(readSet.get(key)).isEqualTo(Optional.of(result)); // 验证读集中包含添加的结果
  }

  @Test // 测试注解
  public void putIntoGetSet_ResultGiven_ShouldHoldWhatsGivenInReadSet() { // 测试向Get集合添加结果的功能
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Get get = prepareGet(); // 准备Get操作
    TransactionResult result = prepareResult(ANY_ID); // 准备事务结果

    // Act // 执行被测试的操作
    snapshot.putIntoGetSet(get, Optional.of(result)); // 将结果添加到Get集合

    // Assert // 验证结果
    assertThat(getSet.get(get)).isEqualTo(Optional.of(result)); // 验证Get集合中包含添加的结果
  }

  @Test // 测试注解
  public void putIntoWriteSet_PutGiven_ShouldHoldWhatsGivenInWriteSet() { // 测试向写集添加Put的功能
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Put put = preparePut(); // 准备Put操作
    Snapshot.Key key = new Snapshot.Key(put); // 创建快照键

    // Act // 执行被测试的操作
    snapshot.putIntoWriteSet(key, put); // 将Put添加到写集

    // Assert // 验证结果
    assertThat(writeSet.get(key)).isEqualTo(put); // 验证写集中包含添加的Put
  }

  @Test // 测试注解
  public void putIntoWriteSet_PutGivenTwice_ShouldHoldMergedPut() { // 测试向写集添加两次Put的合并功能
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Put put1 = preparePut(); // 准备第一个Put操作
    Snapshot.Key key = new Snapshot.Key(put1); // 创建快照键

    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键
    Put put2 = // 准备第二个Put操作，包含不同的列值
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_5) // 设置第三列为不同的值
            .textValue(ANY_NAME_4, null) // 设置第四列为空
            .enableImplicitPreRead() // 启用隐式预读
            .build(); // 构建Put对象

    // Act // 执行被测试的操作
    snapshot.putIntoWriteSet(key, put1); // 第一次添加Put到写集
    snapshot.putIntoWriteSet(key, put2); // 第二次添加Put到写集

    // Assert // 验证结果
    Put mergedPut = writeSet.get(key); // 获取合并后的Put
    assertThat(mergedPut.getColumns()) // 验证合并后的列
        .isEqualTo( // 期望的列映射
            ImmutableMap.of( // 不可变Map
                ANY_NAME_3, // 第三列
                TextColumn.of(ANY_NAME_3, ANY_TEXT_5), // 第三列的值
                ANY_NAME_4, // 第四列
                TextColumn.ofNull(ANY_NAME_4))); // 第四列为空
    assertThat(ConsensusCommitOperationAttributes.isImplicitPreReadEnabled(mergedPut)).isTrue(); // 验证隐式预读已启用
  }

  @Test // 测试注解
  public void putIntoWriteSet_PutGivenAfterDelete_ShouldThrowIllegalArgumentException() { // 测试在删除后添加Put应抛出异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Delete delete = prepareDelete(); // 准备Delete操作
    Snapshot.Key deleteKey = new Snapshot.Key(prepareDelete()); // 创建删除键
    snapshot.putIntoDeleteSet(deleteKey, delete); // 将Delete添加到删除集

    Put put = preparePut(); // 准备Put操作
    Snapshot.Key putKey = new Snapshot.Key(preparePut()); // 创建Put键

    // Act Assert // 执行并验证异常
    assertThatThrownBy(() -> snapshot.putIntoWriteSet(putKey, put)) // 验证抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型
  }

  @Test // 测试注解
  public void
      putIntoWriteSet_PutWithInsertModeEnabledGivenAfterPut_ShouldThrowIllegalArgumentException() { // 测试在Put后添加插入模式Put应抛出异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Put put = preparePut(); // 准备Put操作
    Put putWithInsertModeEnabled = Put.newBuilder(put).enableInsertMode().build(); // 启用插入模式的Put
    Snapshot.Key key = new Snapshot.Key(put); // 创建快照键

    // Act Assert // 执行并验证异常
    snapshot.putIntoWriteSet(key, put); // 添加Put到写集
    assertThatThrownBy(() -> snapshot.putIntoWriteSet(key, putWithInsertModeEnabled)) // 验证抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型
  }

  @Test // 测试注解
  public void
      putIntoWriteSet_PutWithImplicitPreReadEnabledGivenAfterWithInsertModeEnabled_ShouldHoldMergedPutWithoutImplicitPreRead() { // 测试插入模式后添加隐式预读Put的合并功能
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Put putWithInsertModeEnabled = Put.newBuilder(preparePut()).enableInsertMode().build(); // 启用插入模式的Put

    Key partitionKey = Key.ofText(ANY_NAME_1, ANY_TEXT_1); // 创建分区键
    Key clusteringKey = Key.ofText(ANY_NAME_2, ANY_TEXT_2); // 创建聚类键
    Put putWithImplicitPreReadEnabled = // 启用隐式预读的Put
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(partitionKey) // 设置分区键
            .clusteringKey(clusteringKey) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_5) // 设置第三列的值
            .textValue(ANY_NAME_4, null) // 设置第四列为空
            .enableImplicitPreRead() // 启用隐式预读
            .build(); // 构建Put对象

    Snapshot.Key key = new Snapshot.Key(putWithInsertModeEnabled); // 创建快照键

    // Act // 执行被测试的操作
    snapshot.putIntoWriteSet(key, putWithInsertModeEnabled); // 添加插入模式Put到写集
    snapshot.putIntoWriteSet(key, putWithImplicitPreReadEnabled); // 添加隐式预读Put到写集

    // Assert // 验证结果
    Put mergedPut = writeSet.get(key); // 获取合并后的Put
    assertThat(mergedPut.getColumns()) // 验证合并后的列
        .isEqualTo( // 期望的列映射
            ImmutableMap.of( // 不可变Map
                ANY_NAME_3, // 第三列
                TextColumn.of(ANY_NAME_3, ANY_TEXT_5), // 第三列的值
                ANY_NAME_4, // 第四列
                TextColumn.ofNull(ANY_NAME_4))); // 第四列为空
    assertThat(ConsensusCommitOperationAttributes.isInsertModeEnabled(mergedPut)).isTrue(); // 验证插入模式已启用
    assertThat(ConsensusCommitOperationAttributes.isImplicitPreReadEnabled(mergedPut)).isFalse(); // 验证隐式预读未启用
  }

  @Test // 测试注解
  public void putIntoDeleteSet_DeleteGiven_ShouldHoldWhatsGivenInDeleteSet() { // 测试向删除集添加Delete的功能
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Delete delete = prepareDelete(); // 准备Delete操作
    Snapshot.Key key = new Snapshot.Key(delete); // 创建快照键

    // Act // 执行被测试的操作
    snapshot.putIntoDeleteSet(key, delete); // 将Delete添加到删除集

    // Assert // 验证结果
    assertThat(deleteSet.get(key)).isEqualTo(delete); // 验证删除集中包含添加的Delete
  }

  @Test // 测试注解
  public void putIntoDeleteSet_DeleteGivenAfterPut_PutSupercedesDelete() { // 测试在Put后添加Delete，Delete应覆盖Put
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Put put = preparePut(); // 准备Put操作
    Snapshot.Key putKey = new Snapshot.Key(preparePut()); // 创建Put键
    snapshot.putIntoWriteSet(putKey, put); // 将Put添加到写集

    Delete delete = prepareDelete(); // 准备Delete操作
    Snapshot.Key deleteKey = new Snapshot.Key(prepareDelete()); // 创建Delete键

    // Act // 执行被测试的操作
    snapshot.putIntoDeleteSet(deleteKey, delete); // 将Delete添加到删除集

    // Assert // 验证结果
    assertThat(writeSet.size()).isEqualTo(0); // 验证写集为空
    assertThat(deleteSet.size()).isEqualTo(1); // 验证删除集大小为1
    assertThat(deleteSet.get(deleteKey)).isEqualTo(delete); // 验证删除集中包含Delete
  }

  @Test // 测试注解
  public void
      putIntoDeleteSet_DeleteGivenAfterPutWithInsertModeEnabled_ShouldThrowIllegalArgumentException() { // 测试在插入模式Put后添加Delete应抛出异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Delete delete = prepareDelete(); // 准备Delete操作
    Snapshot.Key key = new Snapshot.Key(delete); // 创建快照键

    Put putWithInsertModeEnabled = Put.newBuilder(preparePut()).enableInsertMode().build(); // 启用插入模式的Put
    snapshot.putIntoWriteSet(key, putWithInsertModeEnabled); // 将插入模式Put添加到写集

    // Act Assert // 执行并验证异常
    assertThatThrownBy(() -> snapshot.putIntoDeleteSet(key, delete)) // 验证抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证异常类型
  }

  @Test // 测试注解
  public void putIntoScanSet_ScanGiven_ShouldHoldWhatsGivenInScanSet() { // 测试向扫描集添加Scan的功能
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Scan scan = prepareScan(); // 准备Scan操作
    TransactionResult result = prepareResult(ANY_ID); // 准备事务结果
    Snapshot.Key key = new Snapshot.Key(scan, result, TABLE_METADATA); // 创建快照键
    LinkedHashMap<Snapshot.Key, TransactionResult> expected = // 创建期望的结果映射
        Maps.newLinkedHashMap(Collections.singletonMap(key, result)); // 使用LinkedHashMap保持顺序

    // Act // 执行被测试的操作
    snapshot.putIntoScanSet(scan, expected); // 将Scan结果添加到扫描集

    // Assert // 验证结果
    assertThat(scanSet.get(scan)).isEqualTo(expected); // 验证扫描集中包含期望的结果
  }

  @Test // 测试注解
  public void getResult_KeyNeitherContainedInWriteSetNorReadSet_ShouldReturnEmpty() // 测试获取不在写集和读集中的键应返回空
      throws CrudException { // 可能抛出CRUD异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Snapshot.Key key = new Snapshot.Key(prepareGet()); // 创建快照键

    // Act // 执行被测试的操作
    Optional<TransactionResult> actual = snapshot.getResult(key); // 获取结果

    // Assert // 验证结果
    assertThat(actual).isNotPresent(); // 验证结果为空
  }

  @Test // 测试注解
  public void getResult_KeyContainedInWriteSetButNotContainedInReadSet_ShouldReturnProperResult() // 测试获取在写集中但不在读集中的键应返回正确结果
      throws CrudException { // 可能抛出CRUD异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Put put = preparePut(); // 准备Put操作
    Snapshot.Key key = new Snapshot.Key(prepareGet()); // 创建快照键
    snapshot.putIntoWriteSet(key, put); // 将Put添加到写集

    // Act // 执行被测试的操作
    Optional<TransactionResult> actual = snapshot.getResult(key); // 获取结果

    // Assert // 验证结果
    assertThat(actual).isPresent(); // 验证结果存在

    assertThat(actual.get().contains(ANY_NAME_1)).isTrue(); // 验证包含第一列
    assertThat(actual.get().getText(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 验证第一列的值
    assertThat(actual.get().contains(ANY_NAME_2)).isTrue(); // 验证包含第二列
    assertThat(actual.get().getText(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 验证第二列的值
    assertThat(actual.get().contains(ANY_NAME_3)).isTrue(); // 验证包含第三列
    assertThat(actual.get().getText(ANY_NAME_3)).isEqualTo(ANY_TEXT_3); // 验证第三列的值
    assertThat(actual.get().contains(ANY_NAME_4)).isTrue(); // 验证包含第四列
    assertThat(actual.get().getText(ANY_NAME_4)).isEqualTo(ANY_TEXT_4); // 验证第四列的值
  }

  @Test // 测试注解
  public void getResult_KeyContainedInWriteSetAndReadSetGiven_ShouldReturnMergedResult() // 测试获取在写集和读集中的键应返回合并结果
      throws CrudException { // 可能抛出CRUD异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Put put = preparePutForMergeTest(); // 准备用于合并测试的Put
    Snapshot.Key key = new Snapshot.Key(prepareGet()); // 创建快照键
    TransactionResult result = prepareResult(ANY_ID); // 准备事务结果
    snapshot.putIntoReadSet(key, Optional.of(result)); // 将结果添加到读集
    snapshot.putIntoWriteSet(key, put); // 将Put添加到写集

    // Act // 执行被测试的操作
    Optional<TransactionResult> actual = snapshot.getResult(key); // 获取结果

    // Assert // 验证结果
    assertThat(actual).isPresent(); // 验证结果存在
    assertMergedResultIsEqualTo(actual.get()); // 验证合并结果
  }

  @Test // 测试注解
  public void getResult_KeyContainedInDeleteSetAndReadSetGiven_ShouldReturnEmpty() // 测试获取在删除集和读集中的键应返回空
      throws CrudException { // 可能抛出CRUD异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Delete delete = prepareDelete(); // 准备Delete操作
    Snapshot.Key key = new Snapshot.Key(delete); // 创建快照键
    TransactionResult result = prepareResult(ANY_ID); // 准备事务结果
    snapshot.putIntoReadSet(key, Optional.of(result)); // 将结果添加到读集
    snapshot.putIntoDeleteSet(key, delete); // 将Delete添加到删除集

    // Act // 执行被测试的操作
    Optional<TransactionResult> actual = snapshot.getResult(key); // 获取结果

    // Assert // 验证结果
    assertThat(actual).isNotPresent(); // 验证结果为空
  }

  @Test // 测试注解
  public void
      getResult_KeyNeitherContainedInDeleteSetNorWriteSetButContainedInAndReadSetGiven_ShouldReturnOriginalResult() // 测试获取不在删除集和写集中但在读集中的键应返回原始结果
          throws CrudException { // 可能抛出CRUD异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Snapshot.Key key = new Snapshot.Key(prepareGet()); // 创建快照键
    TransactionResult result = prepareResult(ANY_ID); // 准备事务结果
    snapshot.putIntoReadSet(key, Optional.of(result)); // 将结果添加到读集

    // Act // 执行被测试的操作
    Optional<TransactionResult> actual = snapshot.getResult(key); // 获取结果

    // Assert // 验证结果
    assertThat(actual).isEqualTo(Optional.of(result)); // 验证结果等于原始结果
  }

  @Test // 测试注解
  public void getResult_KeyContainedInWriteSetAndGetNotContainedInGetSet_ShouldReturnEmpty() // 测试获取在写集中但不在Get集中的键应返回空
      throws CrudException { // 可能抛出CRUD异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Get get = prepareGet(); // 准备Get操作
    Snapshot.Key key = new Snapshot.Key(get); // 创建快照键

    // Act // 执行被测试的操作
    Optional<TransactionResult> actual = snapshot.getResult(key, get); // 获取结果

    // Assert // 验证结果
    assertThat(actual).isNotPresent(); // 验证结果为空
  }

  @Test // 测试注解
  public void getResult_KeyContainedInWriteSetAndGetNotContainedInGetSet_ShouldReturnProperResult() // 测试获取在写集中但不在Get集中的键应返回正确结果
      throws CrudException { // 可能抛出CRUD异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Put put = preparePut(); // 准备Put操作
    Get get = prepareGet(); // 准备Get操作
    Snapshot.Key key = new Snapshot.Key(get); // 创建快照键
    snapshot.putIntoWriteSet(key, put); // 将Put添加到写集

    // Act // 执行被测试的操作
    Optional<TransactionResult> actual = snapshot.getResult(key, get); // 获取结果

    // Assert // 验证结果
    assertThat(actual).isPresent(); // 验证结果存在

    assertThat(actual.get().contains(ANY_NAME_1)).isTrue(); // 验证包含第一列
    assertThat(actual.get().getText(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 验证第一列的值
    assertThat(actual.get().contains(ANY_NAME_2)).isTrue(); // 验证包含第二列
    assertThat(actual.get().getText(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 验证第二列的值
    assertThat(actual.get().contains(ANY_NAME_3)).isTrue(); // 验证包含第三列
    assertThat(actual.get().getText(ANY_NAME_3)).isEqualTo(ANY_TEXT_3); // 验证第三列的值
    assertThat(actual.get().contains(ANY_NAME_4)).isTrue(); // 验证包含第四列
    assertThat(actual.get().getText(ANY_NAME_4)).isEqualTo(ANY_TEXT_4); // 验证第四列的值
  }

  @Test // 测试注解
  public void
      getResult_KeyContainedInWriteSetAndGetContainedInGetSetGiven_ShouldReturnMergedResult() // 测试获取在写集和Get集中的键应返回合并结果
          throws CrudException { // 可能抛出CRUD异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Put put = preparePutForMergeTest(); // 准备用于合并测试的Put
    Get get = prepareGet(); // 准备Get操作
    Snapshot.Key key = new Snapshot.Key(get); // 创建快照键
    TransactionResult result = prepareResult(ANY_ID); // 准备事务结果
    snapshot.putIntoGetSet(get, Optional.of(result)); // 将结果添加到Get集
    snapshot.putIntoWriteSet(key, put); // 将Put添加到写集

    // Act // 执行被测试的操作
    Optional<TransactionResult> actual = snapshot.getResult(key, get); // 获取结果

    // Assert // 验证结果
    assertThat(actual).isPresent(); // 验证结果存在
    assertMergedResultIsEqualTo(actual.get()); // 验证合并结果
  }

  @Test // 测试注解
  public void getResult_KeyContainedInDeleteSetAndGetContainedInGetSetGiven_ShouldReturnEmpty() // 测试获取在删除集和Get集中的键应返回空
      throws CrudException { // 可能抛出CRUD异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Delete delete = prepareDelete(); // 准备Delete操作
    Get get = prepareGet(); // 准备Get操作
    Snapshot.Key key = new Snapshot.Key(get); // 创建快照键
    TransactionResult result = prepareResult(ANY_ID); // 准备事务结果
    snapshot.putIntoGetSet(get, Optional.of(result)); // 将结果添加到Get集
    snapshot.putIntoDeleteSet(key, delete); // 将Delete添加到删除集

    // Act // 执行被测试的操作
    Optional<TransactionResult> actual = snapshot.getResult(key, get); // 获取结果

    // Assert // 验证结果
    assertThat(actual).isNotPresent(); // 验证结果为空
  }

  @Test // 测试注解
  public void
      getResult_KeyNeitherContainedInDeleteSetNorWriteSetAndGetContainedInGetSetGiven_ShouldReturnOriginalResult() // 测试获取不在删除集和写集中但在Get集中的键应返回原始结果
          throws CrudException { // 可能抛出CRUD异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Get get = prepareGet(); // 准备Get操作
    Snapshot.Key key = new Snapshot.Key(get); // 创建快照键
    TransactionResult result = prepareResult(ANY_ID); // 准备事务结果
    snapshot.putIntoGetSet(get, Optional.of(result)); // 将结果添加到Get集

    // Act // 执行被测试的操作
    Optional<TransactionResult> actual = snapshot.getResult(key, get); // 获取结果

    // Assert // 验证结果
    assertThat(actual).isEqualTo(Optional.of(result)); // 验证结果等于原始结果
  }

  @Test // 测试注解
  public void
      getResult_KeyContainedInWriteSetAndGetContainedInGetSetWithMatchedConjunctionGiven_ShouldReturnMergedResult() // 测试获取在写集和带匹配条件的Get集中的键应返回合并结果
          throws CrudException { // 可能抛出CRUD异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Put put = preparePutForMergeTest(); // 准备用于合并测试的Put
    ConditionalExpression condition = ConditionBuilder.column(ANY_NAME_3).isEqualToText(ANY_TEXT_5); // 创建条件表达式
    Get get = Get.newBuilder(prepareGet()).where(condition).build(); // 创建带条件的Get操作
    Snapshot.Key key = new Snapshot.Key(get); // 创建快照键
    TransactionResult result = prepareResult(ANY_ID); // 准备事务结果
    snapshot.putIntoGetSet(get, Optional.of(result)); // 将结果添加到Get集
    snapshot.putIntoWriteSet(key, put); // 将Put添加到写集

    // Act // 执行被测试的操作
    Optional<TransactionResult> actual = snapshot.getResult(key, get); // 获取结果

    // Assert // 验证结果
    assertThat(actual).isPresent(); // 验证结果存在
    assertMergedResultIsEqualTo(actual.get()); // 验证合并结果
  }

  @Test // 测试注解
  public void
      getResult_KeyNeitherContainedInDeleteSetNorWriteSetAndGetContainedInGetSetWithUnmatchedConjunction_ShouldReturnOriginalResult() // 测试获取不在删除集和写集中但在带不匹配条件的Get集中的键应返回原始结果
          throws CrudException { // 可能抛出CRUD异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Snapshot.Key key = new Snapshot.Key(prepareGet()); // 创建快照键
    TransactionResult result = prepareResult(ANY_ID); // 准备事务结果
    ConditionalExpression condition = ConditionBuilder.column(ANY_NAME_1).isEqualToText(ANY_TEXT_2); // 创建不匹配的条件表达式
    Get get = Get.newBuilder(prepareGet()).where(condition).build(); // 创建带条件的Get操作
    snapshot.putIntoGetSet(get, Optional.of(result)); // 将结果添加到Get集

    // Act // 执行被测试的操作
    Optional<TransactionResult> actual = snapshot.getResult(key, get); // 获取结果

    // Assert // 验证结果
    assertThat(actual).isEqualTo(Optional.of(result)); // 验证结果等于原始结果
  }

  @Test // 测试注解
  public void
      getResult_KeyContainedInWriteSetAndGetContainedInGetSetWithUnmatchedConjunctionGiven_ShouldReturnEmpty() // 测试获取在写集和带不匹配条件的Get集中的键应返回空
      throws CrudException { // 可能抛出CRUD异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Put put = preparePutForMergeTest(); // 准备用于合并测试的Put
    ConditionalExpression condition = ConditionBuilder.column(ANY_NAME_3).isEqualToText(ANY_TEXT_3); // 创建不匹配的条件表达式
    Get get = Get.newBuilder(prepareGet()).where(condition).build(); // 创建带条件的Get操作
    Snapshot.Key key = new Snapshot.Key(get); // 创建快照键
    TransactionResult result = prepareResult(ANY_ID); // 准备事务结果
    snapshot.putIntoGetSet(get, Optional.of(result)); // 将结果添加到Get集
    snapshot.putIntoWriteSet(key, put); // 将Put添加到写集

    // Act // 执行被测试的操作
    Optional<TransactionResult> actual = snapshot.getResult(key, get); // 获取结果

    // Assert // 验证结果
    assertThat(actual).isEmpty(); // 验证结果为空
  }

  @Test // 测试注解
  public void getResults_ScanNotContainedInScanSetGiven_ShouldReturnEmpty() { // 测试获取不在扫描集中的Scan应返回空
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Scan scan = prepareScan(); // 准备Scan操作

    // Act // 执行被测试的操作
    Optional<LinkedHashMap<Snapshot.Key, TransactionResult>> results = snapshot.getResults(scan); // 获取扫描结果

    // Assert // 验证结果
    assertThat(results.isPresent()).isFalse(); // 验证结果不存在
  }

  @Test // 测试注解
  public void getResults_ScanContainedInScanSetGiven_ShouldReturnProperResults() { // 测试获取在扫描集中的Scan应返回正确结果
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Scan scan = prepareScan(); // 准备Scan操作

    TransactionResult result1 = mock(TransactionResult.class); // Mock第一个事务结果
    TransactionResult result2 = mock(TransactionResult.class); // Mock第二个事务结果
    TransactionResult result3 = mock(TransactionResult.class); // Mock第三个事务结果
    Snapshot.Key key1 = mock(Snapshot.Key.class); // Mock第一个快照键
    Snapshot.Key key2 = mock(Snapshot.Key.class); // Mock第二个快照键
    Snapshot.Key key3 = mock(Snapshot.Key.class); // Mock第三个快照键
    scanSet.put( // 将扫描结果添加到扫描集
        scan, Maps.newLinkedHashMap(ImmutableMap.of(key1, result1, key2, result2, key3, result3))); // 使用LinkedHashMap保持顺序

    // Act // 执行被测试的操作
    Optional<LinkedHashMap<Snapshot.Key, TransactionResult>> results = snapshot.getResults(scan); // 获取扫描结果

    // Assert // 验证结果
    assertThat(results).isPresent(); // 验证结果存在

    Iterator<Map.Entry<Snapshot.Key, TransactionResult>> entryIterator = // 创建结果迭代器
        results.get().entrySet().iterator(); // 获取条目迭代器

    Map.Entry<Snapshot.Key, TransactionResult> entry = entryIterator.next(); // 获取第一个条目
    assertThat(entry.getKey()).isEqualTo(key1); // 验证第一个键
    assertThat(entry.getValue()).isEqualTo(result1); // 验证第一个值

    entry = entryIterator.next(); // 获取第二个条目
    assertThat(entry.getKey()).isEqualTo(key2); // 验证第二个键
    assertThat(entry.getValue()).isEqualTo(result2); // 验证第二个值

    entry = entryIterator.next(); // 获取第三个条目
    assertThat(entry.getKey()).isEqualTo(key3); // 验证第三个键
    assertThat(entry.getValue()).isEqualTo(result3); // 验证第三个值

    assertThat(entryIterator.hasNext()).isFalse(); // 验证没有更多条目
  }

  private void assertMergedResultIsEqualTo(TransactionResult result) { // 验证合并结果的辅助方法
    assertThat(result.getColumns()) // 验证结果列
        .isEqualTo( // 期望的列映射
            ImmutableMap.<String, Column<?>>builder() // 创建不可变Map构建器

                .put(ANY_NAME_1, TextColumn.of(ANY_NAME_1, ANY_TEXT_1)) // 添加第一列
                .put(ANY_NAME_2, TextColumn.of(ANY_NAME_2, ANY_TEXT_2)) // 添加第二列
                .put(ANY_NAME_3, TextColumn.of(ANY_NAME_3, ANY_TEXT_5)) // 添加第三列（合并后的值）
                .put(ANY_NAME_4, TextColumn.of(ANY_NAME_4, null)) // 添加第四列（空值）
                .put(Attribute.ID, TextColumn.of(Attribute.ID, ANY_ID)) // 添加事务ID属性
                .build()); // 构建不可变Map
    assertThat(result.contains(ANY_NAME_1)).isTrue(); // 验证包含第一列
    assertThat(result.getText(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 验证第一列的值
    assertThat(result.contains(ANY_NAME_2)).isTrue(); // 验证包含第二列
    assertThat(result.getText(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 验证第二列的值
    assertThat(result.contains(ANY_NAME_3)).isTrue(); // 验证包含第三列
    assertThat(result.getText(ANY_NAME_3)).isEqualTo(ANY_TEXT_5); // 验证第三列的值
    assertThat(result.contains(ANY_NAME_4)).isTrue(); // 验证包含第四列
    assertThat(result.getText(ANY_NAME_4)).isNull(); // 验证第四列为空
    assertThat(result.contains(Attribute.ID)).isTrue(); // 验证包含事务ID属性
    assertThat(result.getText(Attribute.ID)).isEqualTo(ANY_ID); // 验证事务ID的值

    assertThat(result.getContainedColumnNames()) // 验证包含的列名
        .isEqualTo( // 期望的列名集合
            new HashSet<>( // 创建HashSet
                Arrays.asList(ANY_NAME_1, ANY_NAME_2, ANY_NAME_3, ANY_NAME_4, Attribute.ID))); // 列名列表

    assertThat(result.contains(ANY_NAME_1)).isTrue(); // 验证包含第一列
    assertThat(result.isNull(ANY_NAME_1)).isFalse(); // 验证第一列不为空
    assertThat(result.getText(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 验证第一列的值
    assertThat(result.getAsObject(ANY_NAME_1)).isEqualTo(ANY_TEXT_1); // 验证第一列的对象值

    assertThat(result.contains(ANY_NAME_2)).isTrue(); // 验证包含第二列
    assertThat(result.isNull(ANY_NAME_2)).isFalse(); // 验证第二列不为空
    assertThat(result.getText(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 验证第二列的值
    assertThat(result.getAsObject(ANY_NAME_2)).isEqualTo(ANY_TEXT_2); // 验证第二列的对象值

    assertThat(result.contains(ANY_NAME_3)).isTrue(); // 验证包含第三列
    assertThat(result.isNull(ANY_NAME_3)).isFalse(); // 验证第三列不为空
    assertThat(result.getText(ANY_NAME_3)).isEqualTo(ANY_TEXT_5); // 验证第三列的值
    assertThat(result.getAsObject(ANY_NAME_3)).isEqualTo(ANY_TEXT_5); // 验证第三列的对象值

    assertThat(result.contains(ANY_NAME_4)).isTrue(); // 验证包含第四列
    assertThat(result.isNull(ANY_NAME_4)).isTrue(); // 验证第四列为空
    assertThat(result.getText(ANY_NAME_4)).isNull(); // 验证第四列的文本值为空
    assertThat(result.getAsObject(ANY_NAME_4)).isNull(); // 验证第四列的对象值为空

    assertThat(result.contains(Attribute.ID)).isTrue(); // 验证包含事务ID属性
    assertThat(result.isNull(Attribute.ID)).isFalse(); // 验证事务ID属性不为空
    assertThat(result.getText(Attribute.ID)).isEqualTo(ANY_ID); // 验证事务ID的值
    assertThat(result.getAsObject(Attribute.ID)).isEqualTo(ANY_ID); // 验证事务ID的对象值
  }

  @Test // 测试注解
  public void to_PrepareMutationComposerGivenAndSnapshotIsolationSet_ShouldCallComposerProperly() // 测试转换到准备阶段变更组合器在快照隔离级别下应正确调用组合器
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象，使用快照隔离级别
    Put put = preparePut(); // 准备Put操作
    Delete delete = prepareAnotherDelete(); // 准备Delete操作
    TransactionResult result = prepareResult(ANY_ID); // 准备事务结果
    snapshot.putIntoReadSet(new Snapshot.Key(prepareGet()), Optional.of(result)); // 将结果添加到读集
    snapshot.putIntoReadSet(new Snapshot.Key(prepareAnotherGet()), Optional.of(result)); // 将另一个结果添加到读集
    snapshot.putIntoWriteSet(new Snapshot.Key(put), put); // 将Put添加到写集
    snapshot.putIntoDeleteSet(new Snapshot.Key(delete), delete); // 将Delete添加到删除集
    configureBehavior(); // 配置Mock行为

    // Act // 执行被测试的操作
    snapshot.to(prepareComposer); // 转换到准备阶段变更组合器

    // Assert // 验证结果
    verify(prepareComposer).add(put, result); // 验证调用了添加Put的方法
    verify(prepareComposer).add(delete, result); // 验证调用了添加Delete的方法
  }

  @Test // 测试注解
  public void to_CommitMutationComposerGiven_ShouldCallComposerProperly() // 测试转换到提交阶段变更组合器应正确调用组合器
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Put put = preparePut(); // 准备Put操作
    Delete delete = prepareAnotherDelete(); // 准备Delete操作
    TransactionResult result = prepareResult(ANY_ID); // 准备事务结果
    snapshot.putIntoReadSet(new Snapshot.Key(prepareGet()), Optional.of(result)); // 将结果添加到读集
    snapshot.putIntoReadSet(new Snapshot.Key(prepareAnotherGet()), Optional.of(result)); // 将另一个结果添加到读集
    snapshot.putIntoWriteSet(new Snapshot.Key(put), put); // 将Put添加到写集
    snapshot.putIntoDeleteSet(new Snapshot.Key(delete), delete); // 将Delete添加到删除集

    // Act // 执行被测试的操作
    snapshot.to(commitComposer); // 转换到提交阶段变更组合器

    // Assert // 验证结果
    verify(commitComposer).add(put, result); // 验证调用了添加Put的方法
    verify(commitComposer).add(delete, result); // 验证调用了添加Delete的方法
  }

  @Test // 测试注解
  public void to_RollbackMutationComposerGiven_ShouldCallComposerProperly() // 测试转换到回滚阶段变更组合器应正确调用组合器
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Put put = preparePut(); // 准备Put操作
    Delete delete = prepareAnotherDelete(); // 准备Delete操作
    TransactionResult result = prepareResult(ANY_ID); // 准备事务结果
    snapshot.putIntoReadSet(new Snapshot.Key(prepareGet()), Optional.of(result)); // 将结果添加到读集
    snapshot.putIntoReadSet(new Snapshot.Key(prepareAnotherGet()), Optional.of(result)); // 将另一个结果添加到读集
    snapshot.putIntoWriteSet(new Snapshot.Key(put), put); // 将Put添加到写集
    snapshot.putIntoDeleteSet(new Snapshot.Key(delete), delete); // 将Delete添加到删除集
    configureBehavior(); // 配置Mock行为

    // Act // 执行被测试的操作
    snapshot.to(rollbackComposer); // 转换到回滚阶段变更组合器

    // Assert // 验证结果
    verify(rollbackComposer).add(put, result); // 验证调用了添加Put的方法
    verify(rollbackComposer).add(delete, result); // 验证调用了添加Delete的方法
  }

  @Test // 测试注解
  public void toSerializable_ReadSetNotChanged_ShouldProcessWithoutExceptions() // 测试序列化验证时读集未改变应正常处理
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象，使用可序列化隔离级别
    Get get = prepareAnotherGet(); // 准备Get操作
    Put put = preparePut(); // 准备Put操作
    TransactionResult result = prepareResult(ANY_ID); // 准备事务结果
    TransactionResult txResult = new TransactionResult(result); // 创建事务结果包装
    snapshot.putIntoGetSet(get, Optional.of(txResult)); // 将结果添加到Get集
    snapshot.putIntoWriteSet(new Snapshot.Key(put), put); // 将Put添加到写集
    DistributedStorage storage = mock(DistributedStorage.class); // Mock分布式存储
    Get getForStorage = // 创建用于存储的Get操作
        Get.newBuilder(prepareAnotherGet()).consistency(Consistency.LINEARIZABLE).build(); // 使用线性化一致性
    when(storage.get(getForStorage)).thenReturn(Optional.of(txResult)); // Mock存储的get方法

    // Act Assert // 执行并验证不抛出异常
    assertThatCode(() -> snapshot.toSerializable(storage)).doesNotThrowAnyException(); // 验证不抛出任何异常

    // Assert // 验证结果
    verify(storage).get(getForStorage); // 验证调用了存储的get方法
  }

  @Test // 测试注解
  public void toSerializable_ReadSetUpdated_ShouldThrowValidationConflictException() // 测试序列化验证时读集已更新应抛出验证冲突异常
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象，使用可序列化隔离级别
    Get get = prepareAnotherGet(); // 准备Get操作
    Put put = preparePut(); // 准备Put操作
    TransactionResult txResult = prepareResult(ANY_ID); // 准备事务结果
    snapshot.putIntoGetSet(get, Optional.of(txResult)); // 将结果添加到Get集
    snapshot.putIntoWriteSet(new Snapshot.Key(put), put); // 将Put添加到写集
    DistributedStorage storage = mock(DistributedStorage.class); // Mock分布式存储
    TransactionResult changedTxResult = prepareResult(ANY_ID + "x"); // 准备已改变的事务结果
    Get getForStorage = // 创建用于存储的Get操作
        Get.newBuilder(prepareAnotherGet()).consistency(Consistency.LINEARIZABLE).build(); // 使用线性化一致性
    when(storage.get(getForStorage)).thenReturn(Optional.of(changedTxResult)); // Mock存储的get方法返回改变的结果

    // Act Assert // 执行并验证抛出异常
    assertThatThrownBy(() -> snapshot.toSerializable(storage)) // 验证抛出异常
        .isInstanceOf(ValidationConflictException.class); // 验证异常类型为验证冲突异常

    // Assert // 验证结果
    verify(storage).get(getForStorage); // 验证调用了存储的get方法
  }

  @Test // 测试注解
  public void toSerializable_ReadSetExtended_ShouldThrowValidationConflictException() // 测试序列化验证时读集已扩展应抛出验证冲突异常
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象，使用可序列化隔离级别
    Get get = prepareAnotherGet(); // 准备Get操作
    Put put = preparePut(); // 准备Put操作
    snapshot.putIntoGetSet(get, Optional.empty()); // 将空结果添加到Get集
    snapshot.putIntoWriteSet(new Snapshot.Key(put), put); // 将Put添加到写集
    DistributedStorage storage = mock(DistributedStorage.class); // Mock分布式存储
    TransactionResult txResult = prepareResult(ANY_ID); // 准备事务结果
    Get getForStorage = // 创建用于存储的Get操作
        Get.newBuilder(prepareAnotherGet()).consistency(Consistency.LINEARIZABLE).build(); // 使用线性化一致性
    when(storage.get(getForStorage)).thenReturn(Optional.of(txResult)); // Mock存储的get方法返回结果

    // Act Assert // 执行并验证抛出异常
    assertThatThrownBy(() -> snapshot.toSerializable(storage)) // 验证抛出异常
        .isInstanceOf(ValidationConflictException.class); // 验证异常类型为验证冲突异常

    // Assert // 验证结果
    verify(storage).get(getForStorage); // 验证调用了存储的get方法
  }

  @Test // 测试注解
  public void toSerializable_GetSetWithGetWithIndex_ShouldProcessWithoutExceptions() // 测试序列化验证时带索引的Get集应正常处理
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象，使用可序列化隔离级别
    Get getWithIndex = prepareGetWithIndex(); // 准备带索引的Get操作
    TransactionResult txResult = prepareResult(ANY_ID + "x"); // 准备事务结果
    snapshot.putIntoGetSet(getWithIndex, Optional.of(txResult)); // 将结果添加到Get集
    DistributedStorage storage = mock(DistributedStorage.class); // Mock分布式存储
    Scan scanForStorage = // 创建用于存储的Scan操作
        Scan.newBuilder(prepareScanWithIndex()).consistency(Consistency.LINEARIZABLE).build(); // 使用线性化一致性

    Scanner scanner = mock(Scanner.class); // Mock扫描器
    when(scanner.one()).thenReturn(Optional.of(txResult)).thenReturn(Optional.empty()); // Mock扫描器的one方法
    when(storage.scan(scanForStorage)).thenReturn(scanner); // Mock存储的scan方法

    // Act Assert // 执行并验证不抛出异常
    assertThatCode(() -> snapshot.toSerializable(storage)).doesNotThrowAnyException(); // 验证不抛出任何异常

    // Assert // 验证结果
    verify(storage).scan(scanForStorage); // 验证调用了存储的scan方法
  }

  @Test // 测试注解
  public void
      toSerializable_GetSetWithGetWithIndex_RecordInserted_ShouldThrowValidationConflictException() // 测试序列化验证时带索引的Get集插入记录应抛出验证冲突异常
          throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象，使用可序列化隔离级别
    Get getWithIndex = prepareGetWithIndex(); // 准备带索引的Get操作
    TransactionResult result1 = prepareResult(ANY_ID + "x", ANY_TEXT_1, ANY_TEXT_2); // 准备第一个结果
    TransactionResult result2 = prepareResult(ANY_ID + "xx", ANY_TEXT_1, ANY_TEXT_3); // 准备第二个结果
    snapshot.putIntoGetSet(getWithIndex, Optional.of(result1)); // 将第一个结果添加到Get集
    DistributedStorage storage = mock(DistributedStorage.class); // Mock分布式存储
    Scan scanForStorage = // 创建用于存储的Scan操作
        Scan.newBuilder(prepareScanWithIndex()).consistency(Consistency.LINEARIZABLE).build(); // 使用线性化一致性

    Scanner scanner = mock(Scanner.class); // Mock扫描器
    when(scanner.one()) // Mock扫描器的one方法
        .thenReturn(Optional.of(result1)) // 返回第一个结果
        .thenReturn(Optional.of(result2)) // 返回第二个结果
        .thenReturn(Optional.empty()); // 返回空
    when(storage.scan(scanForStorage)).thenReturn(scanner); // Mock存储的scan方法

    // Act Assert // 执行并验证抛出异常
    assertThatThrownBy(() -> snapshot.toSerializable(storage)) // 验证抛出异常
        .isInstanceOf(ValidationConflictException.class); // 验证异常类型为验证冲突异常

    // Assert // 验证结果
    verify(storage).scan(scanForStorage); // 验证调用了存储的scan方法
  }

  @Test // 测试注解
  public void
      toSerializable_GetSetWithGetWithIndex_RecordInsertedByMyself_ShouldProcessWithoutExceptions() // 测试序列化验证时带索引的Get集插入自己的记录应正常处理
          throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象，使用可序列化隔离级别
    Get getWithIndex = prepareGetWithIndex(); // 准备带索引的Get操作
    TransactionResult result1 = prepareResult(ANY_ID + "x", ANY_TEXT_1, ANY_TEXT_2); // 准备第一个结果
    TransactionResult result2 = prepareResult(ANY_ID, ANY_TEXT_1, ANY_TEXT_3); // 准备第二个结果（自己的事务）
    snapshot.putIntoGetSet(getWithIndex, Optional.of(result1)); // 将第一个结果添加到Get集
    DistributedStorage storage = mock(DistributedStorage.class); // Mock分布式存储
    Scan scanForStorage = // 创建用于存储的Scan操作
        Scan.newBuilder(prepareScanWithIndex()).consistency(Consistency.LINEARIZABLE).build(); // 使用线性化一致性

    Scanner scanner = mock(Scanner.class); // Mock扫描器
    when(scanner.one()) // Mock扫描器的one方法
        .thenReturn(Optional.of(result1)) // 返回第一个结果
        .thenReturn(Optional.of(result2)) // 返回第二个结果
        .thenReturn(Optional.empty()); // 返回空
    when(storage.scan(scanForStorage)).thenReturn(scanner); // Mock存储的scan方法

    // Act Assert // 执行并验证不抛出异常
    assertThatCode(() -> snapshot.toSerializable(storage)).doesNotThrowAnyException(); // 验证不抛出任何异常

    // Assert // 验证结果
    verify(storage).scan(scanForStorage); // 验证调用了存储的scan方法
  }

  @Test // 测试注解
  public void toSerializable_ScanSetNotChanged_ShouldProcessWithoutExceptions() // 测试序列化验证时扫描集未改变应正常处理
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象，使用可序列化隔离级别
    Scan scan = prepareScan(); // 准备Scan操作
    TransactionResult txResult = prepareResult(ANY_ID + "x"); // 准备事务结果
    Snapshot.Key key = new Snapshot.Key(scan, txResult, TABLE_METADATA); // 创建快照键
    snapshot.putIntoScanSet(scan, Maps.newLinkedHashMap(Collections.singletonMap(key, txResult))); // 将扫描结果添加到扫描集
    DistributedStorage storage = mock(DistributedStorage.class); // Mock分布式存储
    Scanner scanner = mock(Scanner.class); // Mock扫描器
    when(scanner.one()).thenReturn(Optional.of(txResult)).thenReturn(Optional.empty()); // Mock扫描器的one方法
    Scan scanForStorage = // 创建用于存储的Scan操作
        Scan.newBuilder(prepareScan()).consistency(Consistency.LINEARIZABLE).build(); // 使用线性化一致性
    when(storage.scan(scanForStorage)).thenReturn(scanner); // Mock存储的scan方法

    // Act Assert // 执行并验证不抛出异常
    assertThatCode(() -> snapshot.toSerializable(storage)).doesNotThrowAnyException(); // 验证不抛出任何异常

    // Assert // 验证结果
    verify(storage).scan(scanForStorage); // 验证调用了存储的scan方法
  }

  @Test // 测试注解
  public void toSerializable_ScanSetUpdated_ShouldThrowValidationConflictException() // 测试序列化验证时扫描集已更新应抛出验证冲突异常
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象，使用可序列化隔离级别
    Scan scan = prepareScan(); // 准备Scan操作
    TransactionResult txResult = prepareResult(ANY_ID); // 准备事务结果
    Snapshot.Key key = new Snapshot.Key(scan, txResult, TABLE_METADATA); // 创建快照键
    snapshot.putIntoScanSet(scan, Maps.newLinkedHashMap(Collections.singletonMap(key, txResult))); // 将扫描结果添加到扫描集
    DistributedStorage storage = mock(DistributedStorage.class); // Mock分布式存储
    TransactionResult changedTxResult = prepareResult(ANY_ID + "x"); // 准备已改变的事务结果
    Scanner scanner = mock(Scanner.class); // Mock扫描器
    when(scanner.one()).thenReturn(Optional.of(changedTxResult)).thenReturn(Optional.empty()); // Mock扫描器的one方法返回改变的结果
    Scan scanForStorage = // 创建用于存储的Scan操作
        Scan.newBuilder(prepareScan()).consistency(Consistency.LINEARIZABLE).build(); // 使用线性化一致性
    when(storage.scan(scanForStorage)).thenReturn(scanner); // Mock存储的scan方法

    // Act Assert // 执行并验证抛出异常
    assertThatThrownBy(() -> snapshot.toSerializable(storage)) // 验证抛出异常
        .isInstanceOf(ValidationConflictException.class); // 验证异常类型为验证冲突异常

    // Assert // 验证结果
    verify(storage).scan(scanForStorage); // 验证调用了存储的scan方法
  }

  @Test // 测试注解
  public void toSerializable_ScanSetUpdatedByMyself_ShouldProcessWithoutExceptions() // 测试序列化验证时扫描集被自己更新应正常处理
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象，使用可序列化隔离级别
    Scan scan = prepareScan(); // 准备Scan操作
    TransactionResult txResult = prepareResult(ANY_ID); // 准备事务结果
    Snapshot.Key key = new Snapshot.Key(scan, txResult, TABLE_METADATA); // 创建快照键
    snapshot.putIntoScanSet(scan, Maps.newLinkedHashMap(Collections.singletonMap(key, txResult))); // 将扫描结果添加到扫描集
    DistributedStorage storage = mock(DistributedStorage.class); // Mock分布式存储
    TransactionResult changedTxResult = prepareResult(ANY_ID); // 准备已改变的事务结果（相同ID）
    Scanner scanner = mock(Scanner.class); // Mock扫描器
    when(scanner.one()).thenReturn(Optional.of(changedTxResult)).thenReturn(Optional.empty()); // Mock扫描器的one方法
    Scan scanForStorage = // 创建用于存储的Scan操作
        Scan.newBuilder(prepareScan()).consistency(Consistency.LINEARIZABLE).build(); // 使用线性化一致性
    when(storage.scan(scanForStorage)).thenReturn(scanner); // Mock存储的scan方法

    // Act Assert // 执行并验证不抛出异常
    assertThatCode(() -> snapshot.toSerializable(storage)).doesNotThrowAnyException(); // 验证不抛出任何异常

    // Assert // 验证结果
    verify(storage).scan(scanForStorage); // 验证调用了存储的scan方法
  }

  @Test // 测试注解
  public void toSerializable_ScanSetExtended_ShouldThrowValidationConflictException() // 测试序列化验证时扫描集已扩展应抛出验证冲突异常
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象，使用可序列化隔离级别
    Scan scan = prepareScan(); // 准备Scan操作
    TransactionResult result = prepareResult(ANY_ID + "x"); // 准备事务结果
    snapshot.putIntoScanSet(scan, Maps.newLinkedHashMap(Collections.emptyMap())); // 将空映射添加到扫描集
    DistributedStorage storage = mock(DistributedStorage.class); // Mock分布式存储
    TransactionResult txResult = new TransactionResult(result); // 创建事务结果包装
    Scanner scanner = mock(Scanner.class); // Mock扫描器
    when(scanner.one()).thenReturn(Optional.of(txResult)).thenReturn(Optional.empty()); // Mock扫描器的one方法
    Scan scanForStorage = // 创建用于存储的Scan操作
        Scan.newBuilder(prepareScan()).consistency(Consistency.LINEARIZABLE).build(); // 使用线性化一致性
    when(storage.scan(scanForStorage)).thenReturn(scanner); // Mock存储的scan方法

    // Act Assert // 执行并验证抛出异常
    assertThatThrownBy(() -> snapshot.toSerializable(storage)) // 验证抛出异常
        .isInstanceOf(ValidationConflictException.class); // 验证异常类型为验证冲突异常

    // Assert // 验证结果
    verify(storage).scan(scanForStorage); // 验证调用了存储的scan方法
  }

  @Test // 测试注解
  public void
      toSerializable_ScanSetWithMultipleRecordsExtended_ShouldThrowValidationConflictException() // 测试序列化验证时多记录扫描集已扩展应抛出验证冲突异常
          throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象，使用可序列化隔离级别
    Scan scan = prepareScan(); // 准备Scan操作
    TransactionResult result1 = prepareResult(ANY_ID + "xx", ANY_TEXT_1, ANY_TEXT_2); // 准备第一个结果
    TransactionResult result2 = prepareResult(ANY_ID + "x", ANY_TEXT_1, ANY_TEXT_3); // 准备第二个结果
    Snapshot.Key key2 = new Snapshot.Key(scan, result2, TABLE_METADATA); // 创建第二个快照键
    snapshot.putIntoScanSet(scan, Maps.newLinkedHashMap(ImmutableMap.of(key2, result2))); // 将第二个结果添加到扫描集
    DistributedStorage storage = mock(DistributedStorage.class); // Mock分布式存储
    Scanner scanner = mock(Scanner.class); // Mock扫描器
    when(scanner.one()) // Mock扫描器的one方法
        .thenReturn(Optional.of(result1)) // 返回第一个结果
        .thenReturn(Optional.of(result2)) // 返回第二个结果
        .thenReturn(Optional.empty()); // 返回空
    Scan scanForStorage = // 创建用于存储的Scan操作
        Scan.newBuilder(prepareScan()).consistency(Consistency.LINEARIZABLE).build(); // 使用线性化一致性
    when(storage.scan(scanForStorage)).thenReturn(scanner); // Mock存储的scan方法

    // Act Assert // 执行并验证抛出异常
    assertThatThrownBy(() -> snapshot.toSerializable(storage)) // 验证抛出异常
        .isInstanceOf(ValidationConflictException.class); // 验证异常类型为验证冲突异常

    // Assert // 验证结果
    verify(storage).scan(scanForStorage); // 验证调用了存储的scan方法
  }

  @Test // 测试注解
  public void toSerializable_ScanSetExtendedByMyself_ShouldProcessWithoutExceptions() // 测试序列化验证时扫描集被自己扩展应正常处理
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象，使用可序列化隔离级别
    Scan scan = prepareScan(); // 准备Scan操作
    TransactionResult result = prepareResult(ANY_ID); // 准备事务结果
    snapshot.putIntoScanSet(scan, Maps.newLinkedHashMap(Collections.emptyMap())); // 将空映射添加到扫描集
    DistributedStorage storage = mock(DistributedStorage.class); // Mock分布式存储
    TransactionResult txResult = new TransactionResult(result); // 创建事务结果包装
    Scanner scanner = mock(Scanner.class); // Mock扫描器
    when(scanner.one()).thenReturn(Optional.of(txResult)).thenReturn(Optional.empty()); // Mock扫描器的one方法
    Scan scanForStorage = // 创建用于存储的Scan操作
        Scan.newBuilder(prepareScan()).consistency(Consistency.LINEARIZABLE).build(); // 使用线性化一致性
    when(storage.scan(scanForStorage)).thenReturn(scanner); // Mock存储的scan方法

    // Act Assert // 执行并验证不抛出异常
    assertThatCode(() -> snapshot.toSerializable(storage)).doesNotThrowAnyException(); // 验证不抛出任何异常

    // Assert // 验证结果
    verify(storage).scan(scanForStorage); // 验证调用了存储的scan方法
  }

  @Test // 测试注解
  public void
      toSerializable_ScanSetWithMultipleRecordsExtendedByMyself_ShouldProcessWithoutExceptions() // 测试序列化验证时多记录扫描集被自己扩展应正常处理
          throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象，使用可序列化隔离级别
    Scan scan = prepareScan(); // 准备Scan操作
    TransactionResult result1 = prepareResult(ANY_ID, ANY_TEXT_1, ANY_TEXT_2); // 准备第一个结果（自己的事务）
    TransactionResult result2 = prepareResult(ANY_ID + "x", ANY_TEXT_1, ANY_TEXT_3); // 准备第二个结果
    Snapshot.Key key2 = new Snapshot.Key(scan, result2, TABLE_METADATA); // 创建第二个快照键
    snapshot.putIntoScanSet(scan, Maps.newLinkedHashMap(ImmutableMap.of(key2, result2))); // 将第二个结果添加到扫描集
    DistributedStorage storage = mock(DistributedStorage.class); // Mock分布式存储
    Scanner scanner = mock(Scanner.class); // Mock扫描器
    when(scanner.one()) // Mock扫描器的one方法
        .thenReturn(Optional.of(result1)) // 返回第一个结果
        .thenReturn(Optional.of(result2)) // 返回第二个结果
        .thenReturn(Optional.empty()); // 返回空
    Scan scanForStorage = // 创建用于存储的Scan操作
        Scan.newBuilder(prepareScan()).consistency(Consistency.LINEARIZABLE).build(); // 使用线性化一致性
    when(storage.scan(scanForStorage)).thenReturn(scanner); // Mock存储的scan方法

    // Act Assert // 执行并验证不抛出异常
    assertThatCode(() -> snapshot.toSerializable(storage)).doesNotThrowAnyException(); // 验证不抛出任何异常

    // Assert // 验证结果
    verify(storage).scan(scanForStorage); // 验证调用了存储的scan方法
  }

  @Test // 测试注解
  public void toSerializable_ScanSetDeleted_ShouldThrowValidationConflictException() // 测试序列化验证时扫描集已删除应抛出验证冲突异常
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象，使用可序列化隔离级别
    Scan scan = prepareScan(); // 准备Scan操作
    TransactionResult txResult = prepareResult(ANY_ID); // 准备事务结果
    Snapshot.Key key = new Snapshot.Key(scan, txResult, TABLE_METADATA); // 创建快照键
    snapshot.putIntoScanSet(scan, Maps.newLinkedHashMap(Collections.singletonMap(key, txResult))); // 将扫描结果添加到扫描集
    DistributedStorage storage = mock(DistributedStorage.class); // Mock分布式存储
    Scanner scanner = mock(Scanner.class); // Mock扫描器
    when(scanner.one()).thenReturn(Optional.empty()); // Mock扫描器的one方法返回空
    Scan scanForStorage = // 创建用于存储的Scan操作
        Scan.newBuilder(prepareScan()).consistency(Consistency.LINEARIZABLE).build(); // 使用线性化一致性
    when(storage.scan(scanForStorage)).thenReturn(scanner); // Mock存储的scan方法

    // Act Assert // 执行并验证抛出异常
    assertThatThrownBy(() -> snapshot.toSerializable(storage)) // 验证抛出异常
        .isInstanceOf(ValidationConflictException.class); // 验证异常类型为验证冲突异常

    // Assert // 验证结果
    verify(storage).scan(scanForStorage); // 验证调用了存储的scan方法
  }

  @Test // 测试注解
  public void
      toSerializable_ScanSetWithMultipleRecordsDeleted_ShouldThrowValidationConflictException() // 测试序列化验证时多记录扫描集已删除应抛出验证冲突异常
          throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象，使用可序列化隔离级别
    Scan scan = prepareScan(); // 准备Scan操作
    TransactionResult result1 = prepareResult(ANY_ID + "xx", ANY_TEXT_1, ANY_TEXT_2); // 准备第一个结果
    TransactionResult result2 = prepareResult(ANY_ID + "x", ANY_TEXT_1, ANY_TEXT_3); // 准备第二个结果
    Snapshot.Key key1 = new Snapshot.Key(scan, result1, TABLE_METADATA); // 创建第一个快照键
    Snapshot.Key key2 = new Snapshot.Key(scan, result2, TABLE_METADATA); // 创建第二个快照键
    snapshot.putIntoScanSet( // 将扫描结果添加到扫描集
        scan, Maps.newLinkedHashMap(ImmutableMap.of(key1, result1, key2, result2))); // 使用LinkedHashMap保持顺序

    DistributedStorage storage = mock(DistributedStorage.class); // Mock分布式存储
    Scanner scanner = mock(Scanner.class); // Mock扫描器
    when(scanner.one()).thenReturn(Optional.of(result2)).thenReturn(Optional.empty()); // Mock扫描器的one方法只返回第二个结果
    Scan scanForStorage = // 创建用于存储的Scan操作
        Scan.newBuilder(prepareScan()).consistency(Consistency.LINEARIZABLE).build(); // 使用线性化一致性
    when(storage.scan(scanForStorage)).thenReturn(scanner); // Mock存储的scan方法

    // Act Assert // 执行并验证抛出异常
    assertThatThrownBy(() -> snapshot.toSerializable(storage)) // 验证抛出异常
        .isInstanceOf(ValidationConflictException.class); // 验证异常类型为验证冲突异常

    // Assert // 验证结果
    verify(storage).scan(scanForStorage); // 验证调用了存储的scan方法
  }

  @Test // 测试注解
  public void toSerializable_MultipleScansInScanSetExist_ShouldProcessWithoutExceptions() // 测试序列化验证时扫描集存在多个扫描应正常处理
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象，使用可序列化隔离级别

    Scan scan1 = // 创建第一个Scan操作
        Scan.newBuilder() // 创建Scan构建器
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .start(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置起始聚类键
            .build(); // 构建Scan对象
    Scan scan2 = // 创建第二个Scan操作
        Scan.newBuilder() // 创建Scan构建器
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_2)) // 设置分区键
            .start(Key.ofText(ANY_NAME_2, ANY_TEXT_1)) // 设置起始聚类键
            .build(); // 构建Scan对象

    Result result1 = // 创建第一个结果
        new TransactionResult( // 创建事务结果包装
            new ResultImpl( // 创建结果实现
                ImmutableMap.of( // 不可变Map
                    ANY_NAME_1, // 第一列
                    TextColumn.of(ANY_NAME_1, ANY_TEXT_1), // 第一列的值
                    ANY_NAME_2, // 第二列
                    TextColumn.of(ANY_NAME_2, ANY_TEXT_2), // 第二列的值
                    Attribute.ID, // 事务ID属性
                    TextColumn.of(Attribute.ID, "id1")), // 事务ID的值
                TABLE_METADATA)); // 表元数据

    Result result2 = // 创建第二个结果
        new TransactionResult( // 创建事务结果包装
            new ResultImpl( // 创建结果实现
                ImmutableMap.of( // 不可变Map
                    ANY_NAME_1, // 第一列
                    TextColumn.of(ANY_NAME_1, ANY_TEXT_2), // 第一列的值
                    ANY_NAME_2, // 第二列
                    TextColumn.of(ANY_NAME_2, ANY_TEXT_1), // 第二列的值
                    Attribute.ID, // 事务ID属性
                    TextColumn.of(Attribute.ID, "id2")), // 事务ID的值
                TABLE_METADATA)); // 表元数据

    Snapshot.Key key1 = new Snapshot.Key(scan1, result1, TABLE_METADATA); // 创建第一个快照键
    Snapshot.Key key2 = new Snapshot.Key(scan2, result2, TABLE_METADATA); // 创建第二个快照键

    snapshot.putIntoScanSet( // 将第一个扫描结果添加到扫描集
        scan1,
        Maps.newLinkedHashMap(Collections.singletonMap(key1, new TransactionResult(result1)))); // 使用LinkedHashMap保持顺序
    snapshot.putIntoScanSet( // 将第二个扫描结果添加到扫描集
        scan2,
        Maps.newLinkedHashMap(Collections.singletonMap(key2, new TransactionResult(result2)))); // 使用LinkedHashMap保持顺序

    DistributedStorage storage = mock(DistributedStorage.class); // Mock分布式存储

    Scanner scanner1 = mock(Scanner.class); // Mock第一个扫描器
    when(scanner1.one()).thenReturn(Optional.of(result1)).thenReturn(Optional.empty()); // Mock第一个扫描器的one方法
    Scan scan1ForStorage = // 创建用于存储的第一个Scan操作
        Scan.newBuilder() // 创建Scan构建器
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .start(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置起始聚类键
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性化
            .build(); // 构建Scan对象
    when(storage.scan(scan1ForStorage)).thenReturn(scanner1); // Mock存储的scan方法

    Scanner scanner2 = mock(Scanner.class); // Mock第二个扫描器
    when(scanner2.one()).thenReturn(Optional.of(result2)).thenReturn(Optional.empty()); // Mock第二个扫描器的one方法
    Scan scan2ForStorage = // 创建用于存储的第二个Scan操作
        Scan.newBuilder() // 创建Scan构建器
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_2)) // 设置分区键
            .start(Key.ofText(ANY_NAME_2, ANY_TEXT_1)) // 设置起始聚类键
            .consistency(Consistency.LINEARIZABLE) // 设置一致性级别为线性化
            .build(); // 构建Scan对象
    when(storage.scan(scan2ForStorage)).thenReturn(scanner2); // Mock存储的scan方法

    // Act Assert // 执行并验证不抛出异常
    assertThatCode(() -> snapshot.toSerializable(storage)).doesNotThrowAnyException(); // 验证不抛出任何异常
  }

  @Test // 测试注解
  public void toSerializable_NullMetadataInReadSetNotChanged_ShouldProcessWithoutExceptions() // 测试序列化验证时读集中的空元数据未改变应正常处理
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象，使用可序列化隔离级别
    Get get = prepareAnotherGet(); // 准备Get操作
    Put put = preparePut(); // 准备Put操作
    TransactionResult result = prepareResultWithNullMetadata(); // 准备空元数据事务结果
    TransactionResult txResult = new TransactionResult(result); // 创建事务结果包装
    snapshot.putIntoGetSet(get, Optional.of(result)); // 将结果添加到Get集
    snapshot.putIntoWriteSet(new Snapshot.Key(put), put); // 将Put添加到写集
    DistributedStorage storage = mock(DistributedStorage.class); // Mock分布式存储
    Get getForStorage = Get.newBuilder(get).consistency(Consistency.LINEARIZABLE).build(); // 创建用于存储的Get操作
    when(storage.get(getForStorage)).thenReturn(Optional.of(txResult)); // Mock存储的get方法

    // Act Assert // 执行并验证不抛出异常
    assertThatCode(() -> snapshot.toSerializable(storage)).doesNotThrowAnyException(); // 验证不抛出任何异常

    // Assert // 验证结果
    verify(storage).get(getForStorage); // 验证调用了存储的get方法
  }

  @Test // 测试注解
  public void toSerializable_NullMetadataInReadSetChanged_ShouldThrowValidationConflictException() // 测试序列化验证时读集中的空元数据已改变应抛出验证冲突异常
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象，使用可序列化隔离级别
    Get get = prepareAnotherGet(); // 准备Get操作
    Put put = preparePut(); // 准备Put操作
    TransactionResult result = prepareResultWithNullMetadata(); // 准备空元数据事务结果
    TransactionResult changedResult = prepareResult(ANY_ID); // 准备已改变的事务结果
    snapshot.putIntoGetSet(get, Optional.of(result)); // 将结果添加到Get集
    snapshot.putIntoWriteSet(new Snapshot.Key(put), put); // 将Put添加到写集
    DistributedStorage storage = mock(DistributedStorage.class); // Mock分布式存储
    Get getForStorage = Get.newBuilder(get).consistency(Consistency.LINEARIZABLE).build(); // 创建用于存储的Get操作
    when(storage.get(getForStorage)).thenReturn(Optional.of(changedResult)); // Mock存储的get方法返回改变的结果

    // Act Assert // 执行并验证抛出异常
    assertThatThrownBy(() -> snapshot.toSerializable(storage)) // 验证抛出异常
        .isInstanceOf(ValidationConflictException.class); // 验证异常类型为验证冲突异常

    // Assert // 验证结果
    verify(storage).get(getForStorage); // 验证调用了存储的get方法
  }

  @Test // 测试注解
  public void toSerializable_ScanWithLimitInScanSet_ShouldProcessWithoutExceptions() // 测试序列化验证时带限制的扫描集应正常处理
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象，使用可序列化隔离级别
    Scan scan = prepareScanWithLimit(1); // 准备带限制的Scan操作
    TransactionResult result1 = prepareResult(ANY_ID + "x"); // 准备第一个结果
    TransactionResult result2 = prepareResult(ANY_ID + "x"); // 准备第二个结果
    Snapshot.Key key1 = new Snapshot.Key(scan, result1, TABLE_METADATA); // 创建第一个快照键
    snapshot.putIntoScanSet(scan, Maps.newLinkedHashMap(Collections.singletonMap(key1, result1))); // 将扫描结果添加到扫描集
    DistributedStorage storage = mock(DistributedStorage.class); // Mock分布式存储
    Scan scanForStorage = // 创建用于存储的Scan操作
        Scan.newBuilder(scan).limit(0).consistency(Consistency.LINEARIZABLE).build(); // 设置限制为0
    Scanner scanner = mock(Scanner.class); // Mock扫描器
    when(scanner.one()) // Mock扫描器的one方法
        .thenReturn(Optional.of(result1)) // 返回第一个结果
        .thenReturn(Optional.of(result2)) // 返回第二个结果
        .thenReturn(Optional.empty()); // 返回空
    when(storage.scan(scanForStorage)).thenReturn(scanner); // Mock存储的scan方法

    // Act Assert // 执行并验证不抛出异常
    assertThatCode(() -> snapshot.toSerializable(storage)).doesNotThrowAnyException(); // 验证不抛出任何异常

    // Assert // 验证结果
    verify(storage).scan(scanForStorage); // 验证调用了存储的scan方法
  }

  @Test // 测试注解
  public void
      toSerializable_ScanWithLimitInScanSet_WhenInsertingFirstRecordIntoScanRange_ShouldThrowValidationConflictException() // 测试序列化验证时带限制的扫描集在扫描范围插入第一条记录应抛出验证冲突异常
          throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象，使用可序列化隔离级别
    Scan scan = prepareScanWithLimit(1); // 准备带限制的Scan操作
    TransactionResult result1 = prepareResult(ANY_ID + "x", ANY_TEXT_1, ANY_TEXT_3); // 准备第一个结果
    TransactionResult result2 = prepareResult(ANY_ID + "x", ANY_TEXT_1, ANY_TEXT_4); // 准备第二个结果
    TransactionResult insertedResult = prepareResult(ANY_ID + "xx", ANY_TEXT_1, ANY_TEXT_2); // 准备插入的结果
    Snapshot.Key key1 = new Snapshot.Key(scan, result1, TABLE_METADATA); // 创建第一个快照键
    snapshot.putIntoScanSet(scan, Maps.newLinkedHashMap(ImmutableMap.of(key1, result1))); // 将扫描结果添加到扫描集
    DistributedStorage storage = mock(DistributedStorage.class); // Mock分布式存储
    Scan scanForStorage = // 创建用于存储的Scan操作
        Scan.newBuilder(scan).limit(0).consistency(Consistency.LINEARIZABLE).build(); // 设置限制为0
    Scanner scanner = mock(Scanner.class); // Mock扫描器
    when(scanner.one()) // Mock扫描器的one方法
        .thenReturn(Optional.of(insertedResult)) // 返回插入的结果
        .thenReturn(Optional.of(result1)) // 返回第一个结果
        .thenReturn(Optional.of(result2)) // 返回第二个结果
        .thenReturn(Optional.empty()); // 返回空
    when(storage.scan(scanForStorage)).thenReturn(scanner); // Mock存储的scan方法

    // Act Assert // 执行并验证抛出异常
    assertThatThrownBy(() -> snapshot.toSerializable(storage)) // 验证抛出异常
        .isInstanceOf(ValidationConflictException.class); // 验证异常类型为验证冲突异常

    // Assert // 验证结果
    verify(storage).scan(scanForStorage); // 验证调用了存储的scan方法
  }

  @Test // 测试注解
  public void
      toSerializable_ScanWithLimitInScanSet_WhenInsertingFirstRecordIntoScanRangeByMyself_ShouldProcessWithoutExceptions() // 测试序列化验证时带限制的扫描集在扫描范围插入自己的第一条记录应正常处理
          throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象，使用可序列化隔离级别
    Scan scan = prepareScanWithLimit(1); // 准备带限制的Scan操作
    TransactionResult result1 = prepareResult(ANY_ID + "x", ANY_TEXT_1, ANY_TEXT_3); // 准备第一个结果
    TransactionResult result2 = prepareResult(ANY_ID + "x", ANY_TEXT_1, ANY_TEXT_4); // 准备第二个结果
    TransactionResult insertedResult = prepareResult(ANY_ID, ANY_TEXT_1, ANY_TEXT_2); // 准备插入的结果（自己的事务）
    Snapshot.Key key1 = new Snapshot.Key(scan, result1, TABLE_METADATA); // 创建第一个快照键
    snapshot.putIntoScanSet(scan, Maps.newLinkedHashMap(ImmutableMap.of(key1, result1))); // 将扫描结果添加到扫描集
    DistributedStorage storage = mock(DistributedStorage.class); // Mock分布式存储
    Scan scanForStorage = // 创建用于存储的Scan操作
        Scan.newBuilder(scan).limit(0).consistency(Consistency.LINEARIZABLE).build(); // 设置限制为0
    Scanner scanner = mock(Scanner.class); // Mock扫描器
    when(scanner.one()) // Mock扫描器的one方法
        .thenReturn(Optional.of(insertedResult)) // 返回插入的结果
        .thenReturn(Optional.of(result1)) // 返回第一个结果
        .thenReturn(Optional.of(result2)) // 返回第二个结果
        .thenReturn(Optional.empty()); // 返回空
    when(storage.scan(scanForStorage)).thenReturn(scanner); // Mock存储的scan方法

    // Act Assert // 执行并验证不抛出异常
    assertThatCode(() -> snapshot.toSerializable(storage)).doesNotThrowAnyException(); // 验证不抛出任何异常

    // Assert // 验证结果
    verify(storage).scan(scanForStorage); // 验证调用了存储的scan方法
  }

  @Test // 测试注解
  public void
      toSerializable_ScanWithLimitInScanSet_WhenInsertingLastRecordIntoScanRange_ShouldThrowValidationConflictException() // 测试序列化验证时带限制的扫描集在扫描范围插入最后一条记录应抛出验证冲突异常
          throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象，使用可序列化隔离级别
    Scan scan = prepareScanWithLimit(3); // 准备带限制的Scan操作
    TransactionResult result1 = prepareResult(ANY_ID + "x", ANY_TEXT_1, ANY_TEXT_2); // 准备第一个结果
    TransactionResult result2 = prepareResult(ANY_ID + "x", ANY_TEXT_1, ANY_TEXT_3); // 准备第二个结果
    TransactionResult insertedResult = prepareResult(ANY_ID + "xx", ANY_TEXT_1, ANY_TEXT_4); // 准备插入的结果

    Snapshot.Key key1 = new Snapshot.Key(scan, result1, TABLE_METADATA); // 创建第一个快照键
    Snapshot.Key key2 = new Snapshot.Key(scan, result2, TABLE_METADATA); // 创建第二个快照键
    snapshot.putIntoScanSet( // 将扫描结果添加到扫描集
        scan, Maps.newLinkedHashMap(ImmutableMap.of(key1, result1, key2, result2))); // 使用LinkedHashMap保持顺序
    DistributedStorage storage = mock(DistributedStorage.class); // Mock分布式存储
    Scan scanForStorage = // 创建用于存储的Scan操作
        Scan.newBuilder(scan).limit(0).consistency(Consistency.LINEARIZABLE).build(); // 设置限制为0
    Scanner scanner = mock(Scanner.class); // Mock扫描器
    when(scanner.one()) // Mock扫描器的one方法
        .thenReturn(Optional.of(result1)) // 返回第一个结果
        .thenReturn(Optional.of(result2)) // 返回第二个结果
        .thenReturn(Optional.of(insertedResult)) // 返回插入的结果
        .thenReturn(Optional.empty()); // 返回空
    when(storage.scan(scanForStorage)).thenReturn(scanner); // Mock存储的scan方法

    // Act Assert // 执行并验证抛出异常
    assertThatThrownBy(() -> snapshot.toSerializable(storage)) // 验证抛出异常
        .isInstanceOf(ValidationConflictException.class); // 验证异常类型为验证冲突异常

    // Assert // 验证结果
    verify(storage).scan(scanForStorage); // 验证调用了存储的scan方法
  }

  @Test // 测试注解
  public void
      toSerializable_ScanWithLimitInScanSet_WhenInsertingLastRecordIntoScanRangeByMyself_ShouldProcessWithoutExceptions() // 测试序列化验证时带限制的扫描集在扫描范围插入自己的最后一条记录应正常处理
          throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象，使用可序列化隔离级别
    Scan scan = prepareScanWithLimit(3); // 准备带限制的Scan操作
    TransactionResult result1 = prepareResult(ANY_ID + "x", ANY_TEXT_1, ANY_TEXT_2); // 准备第一个结果
    TransactionResult result2 = prepareResult(ANY_ID + "x", ANY_TEXT_1, ANY_TEXT_3); // 准备第二个结果
    TransactionResult insertedResult = prepareResult(ANY_ID, ANY_TEXT_1, ANY_TEXT_4); // 准备插入的结果（自己的事务）
    Snapshot.Key key1 = new Snapshot.Key(scan, result1, TABLE_METADATA); // 创建第一个快照键
    Snapshot.Key key2 = new Snapshot.Key(scan, result2, TABLE_METADATA); // 创建第二个快照键
    snapshot.putIntoScanSet( // 将扫描结果添加到扫描集
        scan, Maps.newLinkedHashMap(ImmutableMap.of(key1, result1, key2, result2))); // 使用LinkedHashMap保持顺序
    DistributedStorage storage = mock(DistributedStorage.class); // Mock分布式存储
    Scan scanForStorage = // 创建用于存储的Scan操作
        Scan.newBuilder(scan).limit(0).consistency(Consistency.LINEARIZABLE).build(); // 设置限制为0

    Scanner scanner = mock(Scanner.class); // Mock扫描器
    when(scanner.one()) // Mock扫描器的one方法
        .thenReturn(Optional.of(result1)) // 返回第一个结果
        .thenReturn(Optional.of(result2)) // 返回第二个结果
        .thenReturn(Optional.of(insertedResult)) // 返回插入的结果
        .thenReturn(Optional.empty()); // 返回空
    when(storage.scan(scanForStorage)).thenReturn(scanner); // Mock存储的scan方法

    // Act Assert // 执行并验证不抛出异常
    assertThatCode(() -> snapshot.toSerializable(storage)).doesNotThrowAnyException(); // 验证不抛出任何异常

    // Assert // 验证结果
    verify(storage).scan(scanForStorage); // 验证调用了存储的scan方法
  }

  @Test // 测试注解
  public void
      toSerializable_ScanWithIndexInScanSet_WhenUpdatingRecords_ShouldThrowValidationConflictException() // 测试序列化验证时带索引的扫描集更新记录应抛出验证冲突异常
          throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象，使用可序列化隔离级别
    Scan scan = prepareScanWithIndex(); // 准备带索引的Scan操作
    TransactionResult result1 = prepareResult(ANY_ID + "x", ANY_TEXT_1, ANY_TEXT_1); // 准备第一个结果
    TransactionResult result2 = prepareResult(ANY_ID + "x", ANY_TEXT_2, ANY_TEXT_1); // 准备第二个结果
    TransactionResult result3 = prepareResult(ANY_ID + "x", ANY_TEXT_3, ANY_TEXT_1); // 准备第三个结果
    Snapshot.Key key1 = new Snapshot.Key(scan, result1, TABLE_METADATA); // 创建第一个快照键
    Snapshot.Key key2 = new Snapshot.Key(scan, result2, TABLE_METADATA); // 创建第二个快照键
    Snapshot.Key key3 = new Snapshot.Key(scan, result3, TABLE_METADATA); // 创建第三个快照键
    snapshot.putIntoScanSet( // 将扫描结果添加到扫描集
        scan, Maps.newLinkedHashMap(ImmutableMap.of(key1, result1, key2, result2, key3, result3))); // 使用LinkedHashMap保持顺序

    // 模拟第一个和第三个记录被另一个事务更新
    Scanner scanner = mock(Scanner.class); // Mock扫描器
    when(scanner.one()).thenReturn(Optional.of(result2)).thenReturn(Optional.empty()); // Mock扫描器的one方法只返回第二个结果

    DistributedStorage storage = mock(DistributedStorage.class); // Mock分布式存储
    Scan scanForStorage = // 创建用于存储的Scan操作
        Scan.newBuilder(scan).limit(0).consistency(Consistency.LINEARIZABLE).build(); // 设置限制为0

    when(storage.scan(scanForStorage)).thenReturn(scanner); // Mock存储的scan方法

    // Act Assert // 执行并验证抛出异常
    assertThatThrownBy(() -> snapshot.toSerializable(storage)) // 验证抛出异常
        .isInstanceOf(ValidationConflictException.class); // 验证异常类型为验证冲突异常

    // Assert // 验证结果
    verify(storage).scan(scanForStorage); // 验证调用了存储的scan方法
  }

  @Test // 测试注解
  public void
      toSerializable_ScanWithIndexInScanSet_WhenUpdatingRecordsByMyself_ShouldProcessWithoutExceptions() // 测试序列化验证时带索引的扫描集被自己更新记录应正常处理
          throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象，使用可序列化隔离级别
    Scan scan = prepareScanWithIndex(); // 准备带索引的Scan操作
    TransactionResult result1 = prepareResult(ANY_ID + "x", ANY_TEXT_1, ANY_TEXT_1); // 准备第一个结果
    TransactionResult result2 = prepareResult(ANY_ID + "x", ANY_TEXT_2, ANY_TEXT_1); // 准备第二个结果
    TransactionResult result3 = prepareResult(ANY_ID + "x", ANY_TEXT_3, ANY_TEXT_1); // 准备第三个结果
    Snapshot.Key key1 = new Snapshot.Key(scan, result1, TABLE_METADATA); // 创建第一个快照键
    Snapshot.Key key2 = new Snapshot.Key(scan, result2, TABLE_METADATA); // 创建第二个快照键
    Snapshot.Key key3 = new Snapshot.Key(scan, result3, TABLE_METADATA); // 创建第三个快照键
    snapshot.putIntoScanSet( // 将扫描结果添加到扫描集
        scan, Maps.newLinkedHashMap(ImmutableMap.of(key1, result1, key2, result2, key3, result3))); // 使用LinkedHashMap保持顺序

    // 模拟第一个和第三个记录被自己更新
    snapshot.putIntoWriteSet(key1, preparePut(ANY_TEXT_1, ANY_TEXT_1)); // 将第一个Put添加到写集
    snapshot.putIntoWriteSet(key3, preparePut(ANY_TEXT_3, ANY_TEXT_1)); // 将第三个Put添加到写集
    Scanner scanner = mock(Scanner.class); // Mock扫描器
    when(scanner.one()).thenReturn(Optional.of(result2)).thenReturn(Optional.empty()); // Mock扫描器的one方法只返回第二个结果

    DistributedStorage storage = mock(DistributedStorage.class); // Mock分布式存储
    Scan scanForStorage = // 创建用于存储的Scan操作
        Scan.newBuilder(scan).limit(0).consistency(Consistency.LINEARIZABLE).build(); // 设置限制为0

    when(storage.scan(scanForStorage)).thenReturn(scanner); // Mock存储的scan方法

    // Act Assert // 执行并验证不抛出异常
    assertThatCode(() -> snapshot.toSerializable(storage)).doesNotThrowAnyException(); // 验证不抛出任何异常

    // Assert // 验证结果
    verify(storage).scan(scanForStorage); // 验证调用了存储的scan方法
  }

  @Test // 测试注解
  public void
      toSerializable_ScanWithIndexInScanSet_WhenDeletingRecordsByMyself_ShouldProcessWithoutExceptions() // 测试序列化验证时带索引的扫描集被自己删除记录应正常处理
          throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象，使用可序列化隔离级别
    Scan scan = prepareScanWithIndex(); // 准备带索引的Scan操作
    TransactionResult result1 = prepareResult(ANY_ID + "x", ANY_TEXT_1, ANY_TEXT_1); // 准备第一个结果
    TransactionResult result2 = prepareResult(ANY_ID + "x", ANY_TEXT_2, ANY_TEXT_1); // 准备第二个结果
    TransactionResult result3 = prepareResult(ANY_ID + "x", ANY_TEXT_3, ANY_TEXT_1); // 准备第三个结果
    Snapshot.Key key1 = new Snapshot.Key(scan, result1, TABLE_METADATA); // 创建第一个快照键
    Snapshot.Key key2 = new Snapshot.Key(scan, result2, TABLE_METADATA); // 创建第二个快照键
    Snapshot.Key key3 = new Snapshot.Key(scan, result3, TABLE_METADATA); // 创建第三个快照键
    snapshot.putIntoScanSet( // 将扫描结果添加到扫描集
        scan, Maps.newLinkedHashMap(ImmutableMap.of(key1, result1, key2, result2, key3, result3))); // 使用LinkedHashMap保持顺序

    // 模拟第一个和第三个记录被自己删除
    snapshot.putIntoDeleteSet(key1, prepareDelete(ANY_TEXT_1, ANY_TEXT_1)); // 将第一个Delete添加到删除集
    snapshot.putIntoDeleteSet(key3, prepareDelete(ANY_TEXT_3, ANY_TEXT_1)); // 将第三个Delete添加到删除集
    Scanner scanner = mock(Scanner.class); // Mock扫描器
    when(scanner.one()).thenReturn(Optional.of(result2)).thenReturn(Optional.empty()); // Mock扫描器的one方法只返回第二个结果

    DistributedStorage storage = mock(DistributedStorage.class); // Mock分布式存储
    Scan scanForStorage = // 创建用于存储的Scan操作
        Scan.newBuilder(scan).limit(0).consistency(Consistency.LINEARIZABLE).build(); // 设置限制为0
    when(storage.scan(scanForStorage)).thenReturn(scanner); // Mock存储的scan方法

    // Act Assert // 执行并验证不抛出异常
    assertThatCode(() -> snapshot.toSerializable(storage)).doesNotThrowAnyException(); // 验证不抛出任何异常

    // Assert // 验证结果
    verify(storage).scan(scanForStorage); // 验证调用了存储的scan方法
  }

  @Test // 测试注解
  public void toSerializable_ScannerSetNotChanged_ShouldProcessWithoutExceptions() // 测试序列化验证时扫描器集未改变应正常处理
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象，使用可序列化隔离级别
    Scan scan = prepareScan(); // 准备Scan操作
    TransactionResult result1 = prepareResult(ANY_ID + "x", ANY_TEXT_1, ANY_TEXT_2); // 准备第一个结果
    TransactionResult result2 = prepareResult(ANY_ID + "x", ANY_TEXT_1, ANY_TEXT_3); // 准备第二个结果
    Snapshot.Key key1 = new Snapshot.Key(scan, result1, TABLE_METADATA); // 创建第一个快照键
    snapshot.putIntoScannerSet(scan, Maps.newLinkedHashMap(ImmutableMap.of(key1, result1))); // 将扫描结果添加到扫描器集
    DistributedStorage storage = mock(DistributedStorage.class); // Mock分布式存储
    Scan scanForStorage = Scan.newBuilder(scan).consistency(Consistency.LINEARIZABLE).build(); // 创建用于存储的Scan操作
    Scanner scanner = mock(Scanner.class); // Mock扫描器
    when(scanner.one()) // Mock扫描器的one方法
        .thenReturn(Optional.of(result1)) // 返回第一个结果
        .thenReturn(Optional.of(result2)) // 返回第二个结果
        .thenReturn(Optional.empty()); // 返回空
    when(storage.scan(scanForStorage)).thenReturn(scanner); // Mock存储的scan方法

    // Act Assert // 执行并验证不抛出异常
    assertThatCode(() -> snapshot.toSerializable(storage)).doesNotThrowAnyException(); // 验证不抛出任何异常

    // Assert // 验证结果
    verify(storage).scan(scanForStorage); // 验证调用了存储的scan方法
  }

  @Test // 测试注解
  public void
      verifyNoOverlap_ScanGivenAndDeleteKeyAlreadyPresentInDeleteSet_ShouldThrowIllegalArgumentException() { // 测试验证无重叠时扫描已存在于删除集应抛出异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Delete delete = prepareDelete(); // 准备Delete操作
    Snapshot.Key deleteKey = new Snapshot.Key(delete); // 创建删除键
    snapshot.putIntoDeleteSet(deleteKey, delete); // 将Delete添加到删除集
    Scan scan = prepareScan(); // 准备Scan操作
    TransactionResult result = prepareResult(ANY_ID); // 准备事务结果
    Snapshot.Key key = new Snapshot.Key(scan, result, TABLE_METADATA); // 创建快照键

    // Act Assert // 执行并验证抛出异常
    Throwable thrown = // 捕获异常
        catchThrowable(() -> snapshot.verifyNoOverlap(scan, Collections.singletonMap(key, result))); // 验证无重叠

    // Assert // 验证结果
    assertThat(thrown).isInstanceOf(IllegalArgumentException.class); // 验证异常类型
  }

  @Test // 测试注解
  public void
      verifyNoOverlap_ScanGivenAndPutKeyAlreadyPresentInScanSet_ShouldThrowIllegalArgumentException() { // 测试验证无重叠时扫描已存在于扫描集应抛出异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Put put = preparePut(); // 准备Put操作
    Snapshot.Key putKey = new Snapshot.Key(put); // 创建Put键
    snapshot.putIntoWriteSet(putKey, put); // 将Put添加到写集
    Scan scan = prepareScan(); // 准备Scan操作
    TransactionResult result = prepareResult(ANY_ID); // 准备事务结果
    Snapshot.Key key = new Snapshot.Key(scan, result, TABLE_METADATA); // 创建快照键

    // Act Assert // 执行并验证抛出异常
    Throwable thrown = // 捕获异常
        catchThrowable(() -> snapshot.verifyNoOverlap(scan, Collections.singletonMap(key, result))); // 验证无重叠

    // Assert // 验证结果
    assertThat(thrown).isInstanceOf(IllegalArgumentException.class); // 验证异常类型
  }

  @Test // 测试注解
  public void
      verifyNoOverlap_ScanGivenAndPutWithSamePartitionKeyWithoutClusteringKeyInWriteSet_ShouldThrowIllegalArgumentException() { // 测试验证无重叠时扫描与只有分区键的Put重叠应抛出异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Put put = preparePutWithPartitionKeyOnly(); // 准备只有分区键的Put
    Snapshot.Key putKey = new Snapshot.Key(put); // 创建Put键
    snapshot.putIntoWriteSet(putKey, put); // 将Put添加到写集
    Scan scan = prepareScan(); // 准备Scan操作

    // Act Assert // 执行并验证抛出异常
    Throwable thrown = catchThrowable(() -> snapshot.verifyNoOverlap(scan, Collections.emptyMap())); // 验证无重叠

    // Assert // 验证结果
    assertThat(thrown).isInstanceOf(IllegalArgumentException.class); // 验证异常类型
  }

  @Test // 测试注解
  public void
      verifyNoOverlap_ScanWithNoRangeGivenAndPutInWriteSetOverlappedWithScan_ShouldThrowIllegalArgumentException() { // 测试验证无重叠时无范围扫描与写集中的Put重叠应抛出异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    // "text2" // Put的聚类键值
    Put put = preparePut(); // 准备Put操作
    Snapshot.Key putKey = new Snapshot.Key(put); // 创建Put键
    snapshot.putIntoWriteSet(putKey, put); // 将Put添加到写集
    Scan scan = // 准备无范围的Scan操作
        Scan.newBuilder() // 创建Scan构建器
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            // (-infinite, infinite) // 无限范围
            .build(); // 构建Scan对象

    // Act Assert // 执行并验证抛出异常
    Throwable thrown = catchThrowable(() -> snapshot.verifyNoOverlap(scan, Collections.emptyMap())); // 验证无重叠

    // Assert // 验证结果
    assertThat(thrown).isInstanceOf(IllegalArgumentException.class); // 验证异常类型
  }

  @Test // 测试注解
  public void
      verifyNoOverlap_ScanWithNoRangeGivenButPutInWriteSetNotOverlappedWithScanWithConjunctions_ShouldNotThrowException() { // 测试验证无重叠时无范围扫描与带条件的写集中的Put不重叠不应抛出异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    Put put = preparePut(); // 准备Put操作
    Snapshot.Key putKey = new Snapshot.Key(put); // 创建Put键
    snapshot.putIntoWriteSet(putKey, put); // 将Put添加到写集
    Scan scan = // 准备带条件的无范围Scan操作
        Scan.newBuilder() // 创建Scan构建器
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .where(ConditionBuilder.column(ANY_NAME_3).isEqualToText(ANY_TEXT_4)) // 设置条件
            .build(); // 构建Scan对象

    // Act Assert // 执行并验证不抛出异常
    Throwable thrown = catchThrowable(() -> snapshot.verifyNoOverlap(scan, Collections.emptyMap())); // 验证无重叠

    // Assert // 验证结果
    assertThat(thrown).doesNotThrowAnyException(); // 验证不抛出异常
  }

  @Test // 测试注解
  public void
      verifyNoOverlap_ScanWithRangeGivenAndPutInWriteSetOverlappedWithScan_ShouldThrowIllegalArgumentException() { // 测试验证无重叠时带范围扫描与写集中的Put重叠应抛出异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    // "text2" // Put的聚类键值
    Put put = preparePut(); // 准备Put操作
    Snapshot.Key putKey = new Snapshot.Key(put); // 创建Put键
    snapshot.putIntoWriteSet(putKey, put); // 将Put添加到写集
    Scan scan1 = // 准备第一个带范围的Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建
            // ["text1", "text3"] // 范围包含text2
            .start(Key.ofText(ANY_NAME_2, ANY_TEXT_1), true) // 设置起始键（包含）
            .end(Key.ofText(ANY_NAME_2, ANY_TEXT_3), true) // 设置结束键（包含）
            .build(); // 构建Scan对象
    Scan scan2 = // 准备第二个带范围的Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建
            // ["text2", "text3"] // 范围包含text2
            .start(Key.ofText(ANY_NAME_2, ANY_TEXT_2), true) // 设置起始键（包含）
            .end(Key.ofText(ANY_NAME_2, ANY_TEXT_3), true) // 设置结束键（包含）
            .build(); // 构建Scan对象
    Scan scan3 = // 准备第三个带范围的Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建
            // ["text1", "text2"] // 范围包含text2
            .start(Key.ofText(ANY_NAME_2, ANY_TEXT_1), true) // 设置起始键（包含）
            .end(Key.ofText(ANY_NAME_2, ANY_TEXT_2), true) // 设置结束键（包含）
            .build(); // 构建Scan对象
    Scan scan4 = // 准备第四个带范围的Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建
            // ("text2", "text3"] // 范围不包含text2
            .start(Key.ofText(ANY_NAME_2, ANY_TEXT_2), false) // 设置起始键（不包含）
            .end(Key.ofText(ANY_NAME_2, ANY_TEXT_3), true) // 设置结束键（包含）
            .build(); // 构建Scan对象
    Scan scan5 = // 准备第五个带范围的Scan操作
        Scan.newBuilder(prepareScan()) // 基于prepareScan创建
            // ["text1", "text2") // 范围不包含text2
            .start(Key.ofText(ANY_NAME_2, ANY_TEXT_1), true) // 设置起始键（包含）
            .end(Key.ofText(ANY_NAME_2, ANY_TEXT_2), false) // 设置结束键（不包含）
            .build(); // 构建Scan对象

    // Act Assert // 执行并验证异常
    Throwable thrown1 = // 捕获第一个异常
        catchThrowable(() -> snapshot.verifyNoOverlap(scan1, Collections.emptyMap())); // 验证无重叠
    Throwable thrown2 = // 捕获第二个异常
        catchThrowable(() -> snapshot.verifyNoOverlap(scan2, Collections.emptyMap())); // 验证无重叠
    Throwable thrown3 = // 捕获第三个异常
        catchThrowable(() -> snapshot.verifyNoOverlap(scan3, Collections.emptyMap())); // 验证无重叠
    Throwable thrown4 = // 捕获第四个异常
        catchThrowable(() -> snapshot.verifyNoOverlap(scan4, Collections.emptyMap())); // 验证无重叠
    Throwable thrown5 = // 捕获第五个异常
        catchThrowable(() -> snapshot.verifyNoOverlap(scan5, Collections.emptyMap())); // 验证无重叠

    // Assert // 验证结果
    assertThat(thrown1).isInstanceOf(IllegalArgumentException.class); // 验证第一个异常类型
    assertThat(thrown2).isInstanceOf(IllegalArgumentException.class); // 验证第二个异常类型
    assertThat(thrown3).isInstanceOf(IllegalArgumentException.class); // 验证第三个异常类型
    assertThat(thrown4).doesNotThrowAnyException(); // 验证第四个不抛出异常
    assertThat(thrown5).doesNotThrowAnyException(); // 验证第五个不抛出异常
  }

  @Test // 测试注解
  public void
      verifyNoOverlap_ScanWithEndSideInfiniteRangeGivenAndPutInWriteSetOverlappedWithScan_ShouldThrowIllegalArgumentException() { // 测试验证无重叠时结束侧无限范围扫描与写集中的Put重叠应抛出异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    // "text2" // Put的聚类键值
    Put put = preparePut(); // 准备Put操作
    Snapshot.Key putKey = new Snapshot.Key(put); // 创建Put键
    snapshot.putIntoWriteSet(putKey, put); // 将Put添加到写集
    Scan scan1 = // 准备第一个带结束侧无限范围的Scan操作
        Scan.newBuilder() // 创建Scan构建器
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            // (-infinite, "text3"] // 结束侧无限范围包含text2
            .end(Key.ofText(ANY_NAME_2, ANY_TEXT_3), true) // 设置结束键（包含）
            .build(); // 构建Scan对象
    Scan scan2 = // 准备第二个带结束侧无限范围的Scan操作
        Scan.newBuilder() // 创建Scan构建器
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            // (-infinite, "text2"] // 结束侧无限范围包含text2
            .end(Key.ofText(ANY_NAME_2, ANY_TEXT_2), true) // 设置结束键（包含）
            .build(); // 构建Scan对象
    Scan scan3 = // 准备第三个带结束侧无限范围的Scan操作
        Scan.newBuilder() // 创建Scan构建器
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            // (-infinite, "text2") // 结束侧无限范围不包含text2
            .end(Key.ofText(ANY_NAME_2, ANY_TEXT_2), false) // 设置结束键（不包含）
            .build(); // 构建Scan对象

    // Act Assert // 执行并验证异常
    Throwable thrown1 = // 捕获第一个异常
        catchThrowable(() -> snapshot.verifyNoOverlap(scan1, Collections.emptyMap())); // 验证无重叠
    Throwable thrown2 = // 捕获第二个异常
        catchThrowable(() -> snapshot.verifyNoOverlap(scan2, Collections.emptyMap())); // 验证无重叠
    Throwable thrown3 = // 捕获第三个异常
        catchThrowable(() -> snapshot.verifyNoOverlap(scan3, Collections.emptyMap())); // 验证无重叠

    // Assert // 验证结果
    assertThat(thrown1).isInstanceOf(IllegalArgumentException.class); // 验证第一个异常类型
    assertThat(thrown2).isInstanceOf(IllegalArgumentException.class); // 验证第二个异常类型
    assertThat(thrown3).doesNotThrowAnyException(); // 验证第三个不抛出异常
  }

  @Test // 测试注解
  public void
      verifyNoOverlap_ScanWithStartSideInfiniteRangeGivenAndPutInWriteSetOverlappedWithScan_ShouldThrowIllegalArgumentException() { // 测试验证无重叠时起始侧无限范围扫描与写集中的Put重叠应抛出异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    // "text2" // Put的聚类键值
    Put put = preparePut(); // 准备Put操作
    Snapshot.Key putKey = new Snapshot.Key(put); // 创建Put键
    snapshot.putIntoWriteSet(putKey, put); // 将Put添加到写集
    Scan scan1 = // 准备第一个带起始侧无限范围的Scan操作
        Scan.newBuilder() // 创建Scan构建器
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            // ["text1", infinite) // 起始侧无限范围包含text2
            .start(Key.ofText(ANY_NAME_2, ANY_TEXT_1), true) // 设置起始键（包含）
            .build(); // 构建Scan对象
    Scan scan2 = // 准备第二个带起始侧无限范围的Scan操作
        Scan.newBuilder() // 创建Scan构建器
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            // ["text2", infinite) // 起始侧无限范围包含text2
            .start(Key.ofText(ANY_NAME_2, ANY_TEXT_2), true) // 设置起始键（包含）
            .build(); // 构建Scan对象
    Scan scan3 = // 准备第三个带起始侧无限范围的Scan操作
        Scan.newBuilder() // 创建Scan构建器
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            // ("text2", infinite) // 起始侧无限范围不包含text2
            .start(Key.ofText(ANY_NAME_2, ANY_TEXT_2), false) // 设置起始键（不包含）
            .build(); // 构建Scan对象

    // Act Assert // 执行并验证异常
    Throwable thrown1 = // 捕获第一个异常
        catchThrowable(() -> snapshot.verifyNoOverlap(scan1, Collections.emptyMap())); // 验证无重叠
    Throwable thrown2 = // 捕获第二个异常
        catchThrowable(() -> snapshot.verifyNoOverlap(scan2, Collections.emptyMap())); // 验证无重叠
    Throwable thrown3 = // 捕获第三个异常
        catchThrowable(() -> snapshot.verifyNoOverlap(scan3, Collections.emptyMap())); // 验证无重叠

    // Assert // 验证结果
    assertThat(thrown1).isInstanceOf(IllegalArgumentException.class); // 验证第一个异常类型
    assertThat(thrown2).isInstanceOf(IllegalArgumentException.class); // 验证第二个异常类型
    assertThat(thrown3).doesNotThrowAnyException(); // 验证第三个不抛出异常
  }

  @Test // 测试注解
  public void verifyNoOverlap_ScanWithIndexGivenAndPutInWriteSetInSameTable_ShouldThrowException() { // 测试验证无重叠时带索引的扫描与同一表中的Put重叠应抛出异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象
    Put put = preparePut(); // 准备Put操作
    Snapshot.Key putKey = new Snapshot.Key(put); // 创建Put键
    snapshot.putIntoWriteSet(putKey, put); // 将Put添加到写集
    Scan scan = // 准备带索引的Scan操作
        Scan.newBuilder() // 创建Scan构建器
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .indexKey(Key.ofText(ANY_NAME_4, ANY_TEXT_4)) // 设置索引键
            .build(); // 构建Scan对象
    TransactionResult result = prepareResult(ANY_ID); // 准备事务结果
    Snapshot.Key key = new Snapshot.Key(scan, result, TABLE_METADATA); // 创建快照键

    // Act // 执行被测试的操作
    Throwable thrown = // 捕获异常
        catchThrowable(() -> snapshot.verifyNoOverlap(scan, Collections.singletonMap(key, result))); // 验证无重叠

    // Assert // 验证结果
    assertThat(thrown).isInstanceOf(IllegalArgumentException.class); // 验证异常类型
  }

  @Test // 测试注解
  public void
      verifyNoOverlap_ScanWithIndexGivenAndPutInWriteSetInDifferentTable_ShouldNotThrowException() { // 测试验证无重叠时带索引的扫描与不同表中的Put不重叠不应抛出异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象
    Put put = // 准备Put操作
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME_2) // 设置不同的表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_1)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .build(); // 构建Put对象
    Snapshot.Key putKey = new Snapshot.Key(put); // 创建Put键
    snapshot.putIntoWriteSet(putKey, put); // 将Put添加到写集
    Scan scan = // 准备带索引的Scan操作
        Scan.newBuilder() // 创建Scan构建器
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .indexKey(Key.ofText(ANY_NAME_4, ANY_TEXT_4)) // 设置索引键
            .build(); // 构建Scan对象
    TransactionResult result = prepareResult(ANY_ID); // 准备事务结果
    Snapshot.Key key = new Snapshot.Key(scan, result, TABLE_METADATA); // 创建快照键

    // Act Assert // 执行并验证不抛出异常
    Throwable thrown = // 捕获异常
        catchThrowable(() -> snapshot.verifyNoOverlap(scan, Collections.singletonMap(key, result))); // 验证无重叠

    // Assert // 验证结果
    assertThat(thrown).doesNotThrowAnyException(); // 验证不抛出异常
  }

  @Test // 测试注解
  public void verifyNoOverlap_ScanWithIndexAndPutWithSameIndexKeyGiven_ShouldThrowException() { // 测试验证无重叠时带索引的扫描与相同索引键的Put重叠应抛出异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象
    Put put1 = // 准备第一个Put操作
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_2)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_1)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置第三列的值
            .build(); // 构建Put对象
    Put put2 = // 准备第二个Put操作
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_2)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_4, ANY_TEXT_4) // 设置第四列的值
            .build(); // 构建Put对象
    Snapshot.Key putKey1 = new Snapshot.Key(put1); // 创建第一个Put键
    Snapshot.Key putKey2 = new Snapshot.Key(put2); // 创建第二个Put键
    snapshot.putIntoWriteSet(putKey1, put1); // 将第一个Put添加到写集
    snapshot.putIntoWriteSet(putKey2, put2); // 将第二个Put添加到写集
    Scan scan = // 准备带索引的Scan操作
        Scan.newBuilder() // 创建Scan构建器
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .indexKey(Key.ofText(ANY_NAME_4, ANY_TEXT_4)) // 设置索引键
            .build(); // 构建Scan对象
    TransactionResult result = prepareResult(ANY_ID); // 准备事务结果
    Snapshot.Key key = new Snapshot.Key(scan, result, TABLE_METADATA); // 创建快照键

    // Act // 执行被测试的操作
    Throwable thrown = // 捕获异常
        catchThrowable(() -> snapshot.verifyNoOverlap(scan, Collections.singletonMap(key, result))); // 验证无重叠

    // Assert // 验证结果
    assertThat(thrown).isInstanceOf(IllegalArgumentException.class); // 验证异常类型
  }

  @Test // 测试注解
  public void
      verifyNoOverlap_ScanWithIndexAndPutWithSameIndexKeyGivenButNotOverlappedWithScanWithConjunctions_ShouldNotThrowException() { // 测试验证无重叠时带索引的扫描与相同索引键的Put但带条件不重叠不应抛出异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象
    Put put1 = // 准备第一个Put操作
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_2)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_1)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_3) // 设置第三列的值
            .build(); // 构建Put对象
    Put put2 = // 准备第二个Put操作
        Put.newBuilder() // 创建Put构建器
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .partitionKey(Key.ofText(ANY_NAME_1, ANY_TEXT_2)) // 设置分区键
            .clusteringKey(Key.ofText(ANY_NAME_2, ANY_TEXT_2)) // 设置聚类键
            .textValue(ANY_NAME_3, ANY_TEXT_4) // 设置第三列的值
            .textValue(ANY_NAME_4, ANY_TEXT_4) // 设置第四列的值
            .build(); // 构建Put对象
    Snapshot.Key putKey1 = new Snapshot.Key(put1); // 创建第一个Put键
    Snapshot.Key putKey2 = new Snapshot.Key(put2); // 创建第二个Put键
    snapshot.putIntoWriteSet(putKey1, put1); // 将第一个Put添加到写集
    snapshot.putIntoWriteSet(putKey2, put2); // 将第二个Put添加到写集
    Scan scan = // 准备带索引和条件的Scan操作
        Scan.newBuilder() // 创建Scan构建器
            .namespace(ANY_NAMESPACE_NAME) // 设置命名空间
            .table(ANY_TABLE_NAME) // 设置表名
            .indexKey(Key.ofText(ANY_NAME_4, ANY_TEXT_4)) // 设置索引键
            .where(ConditionBuilder.column(ANY_NAME_3).isEqualToText(ANY_TEXT_3)) // 设置条件
            .build(); // 构建Scan对象
    TransactionResult result = prepareResult(ANY_ID); // 准备事务结果
    Snapshot.Key key = new Snapshot.Key(scan, result, TABLE_METADATA); // 创建快照键

    // Act // 执行被测试的操作
    Throwable thrown = // 捕获异常
        catchThrowable(() -> snapshot.verifyNoOverlap(scan, Collections.singletonMap(key, result))); // 验证无重叠

    // Assert // 验证结果
    assertThat(thrown).doesNotThrowAnyException(); // 验证不抛出异常
  }

  @Test // 测试注解
  public void verifyNoOverlap_ScanAllGivenAndPutInWriteSetInSameTable_ShouldThrowException() { // 测试验证无重叠时全表扫描与同一表中的Put重叠应抛出异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    // "text2" // Put的聚类键值
    Put put = preparePut(); // 准备Put操作
    Snapshot.Key putKey = new Snapshot.Key(put); // 创建Put键
    snapshot.putIntoWriteSet(putKey, put); // 将Put添加到写集
    Scan scanAll = // 准备全表扫描操作
        ScanAll.newBuilder().namespace(ANY_NAMESPACE_NAME).table(ANY_TABLE_NAME).all().build(); // 创建全表扫描
    TransactionResult result = prepareResult(ANY_ID); // 准备事务结果
    Snapshot.Key key = new Snapshot.Key(scanAll, result, TABLE_METADATA); // 创建快照键

    // Act Assert // 执行并验证抛出异常
    Throwable thrown = // 捕获异常
        catchThrowable( // 捕获异常
            () -> snapshot.verifyNoOverlap(scanAll, Collections.singletonMap(key, result))); // 验证无重叠

    // Assert // 验证结果
    assertThat(thrown).isInstanceOf(IllegalArgumentException.class); // 验证异常类型
  }

  @Test // 测试注解
  public void
      verifyNoOverlap_ScanAllGivenAndPutInWriteSetNotOverlappingWithScanAll_ShouldNotThrowException() { // 测试验证无重叠时全表扫描与不同表中的Put不重叠不应抛出异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SNAPSHOT); // 准备快照对象
    // "text2" // Put的聚类键值
    Put put = preparePut(); // 准备Put操作
    Snapshot.Key putKey = new Snapshot.Key(put); // 创建Put键
    snapshot.putIntoWriteSet(putKey, put); // 将Put添加到写集
    Scan scanAll = // 准备不同表的全表扫描操作
        ScanAll.newBuilder().namespace(ANY_NAMESPACE_NAME_2).table(ANY_TABLE_NAME_2).all().build(); // 创建全表扫描
    TransactionResult result = prepareResult(ANY_ID); // 准备事务结果
    Snapshot.Key key = new Snapshot.Key(scanAll, result, TABLE_METADATA); // 创建快照键

    // Act Assert // 执行并验证不抛出异常
    Throwable thrown = // 捕获异常
        catchThrowable( // 捕获异常
            () -> snapshot.verifyNoOverlap(scanAll, Collections.singletonMap(key, result))); // 验证无重叠

    // Assert // 验证结果
    assertThat(thrown).doesNotThrowAnyException(); // 验证不抛出异常
  }

  @Test // 测试注解
  public void verifyNoOverlap_CrossPartitionScanGivenAndPutInSameTable_ShouldThrowException() { // 测试验证无重叠时跨分区扫描与同一表中的Put重叠应抛出异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象
    Put put = preparePut(); // 准备Put操作
    Snapshot.Key putKey = new Snapshot.Key(put); // 创建Put键
    snapshot.putIntoWriteSet(putKey, put); // 将Put添加到写集
    Scan scan = prepareCrossPartitionScan(); // 准备跨分区扫描操作
    TransactionResult result = prepareResult(ANY_ID); // 准备事务结果
    Snapshot.Key key = new Snapshot.Key(scan, result, TABLE_METADATA); // 创建快照键

    // Act // 执行被测试的操作
    Throwable thrown = // 捕获异常
        catchThrowable(() -> snapshot.verifyNoOverlap(scan, Collections.singletonMap(key, result))); // 验证无重叠

    // Assert // 验证结果
    assertThat(thrown).isInstanceOf(IllegalArgumentException.class); // 验证异常类型
  }

  @Test // 测试注解
  public void
      verifyNoOverlap_CrossPartitionScanGivenAndPutInDifferentNamespace_ShouldNotThrowException() { // 测试验证无重叠时跨分区扫描与不同命名空间中的Put不重叠不应抛出异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象
    Put put = preparePut(); // 准备Put操作
    Snapshot.Key putKey = new Snapshot.Key(put); // 创建Put键
    snapshot.putIntoWriteSet(putKey, put); // 将Put添加到写集
    Scan scan = prepareCrossPartitionScan(ANY_NAMESPACE_NAME_2, ANY_TABLE_NAME); // 准备不同命名空间的跨分区扫描操作
    TransactionResult result = prepareResult(ANY_ID); // 准备事务结果
    Snapshot.Key key = new Snapshot.Key(scan, result, TABLE_METADATA); // 创建快照键

    // Act // 执行被测试的操作
    Throwable thrown = // 捕获异常
        catchThrowable(() -> snapshot.verifyNoOverlap(scan, Collections.singletonMap(key, result))); // 验证无重叠

    // Assert // 验证结果
    assertThat(thrown).doesNotThrowAnyException(); // 验证不抛出异常
  }

  @Test // 测试注解
  public void
      verifyNoOverlap_CrossPartitionScanGivenAndPutInDifferentTable_ShouldNotThrowException() { // 测试验证无重叠时跨分区扫描与不同表中的Put不重叠不应抛出异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象
    Put put = preparePut(); // 准备Put操作
    Snapshot.Key putKey = new Snapshot.Key(put); // 创建Put键
    snapshot.putIntoWriteSet(putKey, put); // 将Put添加到写集
    Scan scan = prepareCrossPartitionScan(ANY_NAMESPACE_NAME, ANY_TABLE_NAME_2); // 准备不同表的跨分区扫描操作
    TransactionResult result = prepareResult(ANY_ID); // 准备事务结果
    Snapshot.Key key = new Snapshot.Key(scan, result, TABLE_METADATA); // 创建快照键

    // Act // 执行被测试的操作
    Throwable thrown = // 捕获异常
        catchThrowable(() -> snapshot.verifyNoOverlap(scan, Collections.singletonMap(key, result))); // 验证无重叠

    // Assert // 验证结果
    assertThat(thrown).doesNotThrowAnyException(); // 验证不抛出异常
  }

  @Test // 测试注解
  public void
      verifyNoOverlap_CrossPartitionScanGivenAndNewPutInSameTableAndAllConditionsMatch_ShouldThrowException() { // 测试验证无重叠时跨分区扫描与同一表中所有条件匹配的新Put重叠应抛出异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象
    Put put = preparePutWithIntColumns(); // 准备包含整数列的Put操作
    Snapshot.Key putKey = new Snapshot.Key(put); // 创建Put键
    snapshot.putIntoWriteSet(putKey, put); // 将Put添加到写集
    Scan scan = // 准备带条件的跨分区扫描操作
        Scan.newBuilder(prepareCrossPartitionScan()) // 基于prepareCrossPartitionScan创建
            .clearConditions() // 清除条件
            .where( // 设置条件集合
                ConditionSetBuilder.andConditionSet( // 创建AND条件集合
                        ImmutableSet.of( // 不可变Set
                            ConditionBuilder.column(ANY_NAME_1).isEqualToInt(ANY_INT_1), // 第一列等于ANY_INT_1
                            ConditionBuilder.column(ANY_NAME_2).isNotEqualToInt(ANY_INT_2), // 第二列不等于ANY_INT_2
                            ConditionBuilder.column(ANY_NAME_3).isGreaterThanInt(ANY_INT_0), // 第三列大于ANY_INT_0
                            ConditionBuilder.column(ANY_NAME_4) // 第四列
                                .isGreaterThanOrEqualToInt(ANY_INT_1), // 大于等于ANY_INT_1
                            ConditionBuilder.column(ANY_NAME_5).isLessThanInt(ANY_INT_2), // 第五列小于ANY_INT_2
                            ConditionBuilder.column(ANY_NAME_6).isLessThanOrEqualToInt(ANY_INT_1), // 第六列小于等于ANY_INT_1
                            ConditionBuilder.column(ANY_NAME_7).isNotNullInt(), // 第七列不为空
                            ConditionBuilder.column(ANY_NAME_8).isNullInt())) // 第八列为空
                    .build()) // 构建条件集合
            .build(); // 构建Scan对象

    // Act // 执行被测试的操作
    Throwable thrown = catchThrowable(() -> snapshot.verifyNoOverlap(scan, Collections.emptyMap())); // 验证无重叠

    // Assert // 验证结果
    assertThat(thrown).isInstanceOf(IllegalArgumentException.class); // 验证异常类型
  }

  @Test // 测试注解
  public void
      verifyNoOverlap_CrossPartitionScanGivenAndNewPutInSameTableAndAnyConjunctionMatch_ShouldThrowException() { // 测试验证无重叠时跨分区扫描与同一表中任意条件匹配的新Put重叠应抛出异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象
    Put put = preparePut(); // 准备Put操作
    Snapshot.Key putKey = new Snapshot.Key(put); // 创建Put键
    snapshot.putIntoWriteSet(putKey, put); // 将Put添加到写集
    Scan scan = // 准备带OR条件的跨分区扫描操作
        Scan.newBuilder(prepareCrossPartitionScan()) // 基于prepareCrossPartitionScan创建
            .clearConditions() // 清除条件
            .where(ConditionBuilder.column(ANY_NAME_3).isEqualToText(ANY_TEXT_1)) // 设置第一个条件
            .or(ConditionBuilder.column(ANY_NAME_4).isEqualToText(ANY_TEXT_4)) // 设置OR条件
            .build(); // 构建Scan对象

    // Act // 执行被测试的操作
    Throwable thrown = catchThrowable(() -> snapshot.verifyNoOverlap(scan, Collections.emptyMap())); // 验证无重叠

    // Assert // 验证结果
    assertThat(thrown).isInstanceOf(IllegalArgumentException.class); // 验证异常类型
  }

  @Test // 测试注解
  public void
      verifyNoOverlap_CrossPartitionScanGivenAndNewPutInSameTableAndLikeConditionsMatch_ShouldThrowException() { // 测试验证无重叠时跨分区扫描与同一表中LIKE条件匹配的新Put重叠应抛出异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象
    Put put = preparePut(); // 准备Put操作
    Snapshot.Key putKey = new Snapshot.Key(put); // 创建Put键
    snapshot.putIntoWriteSet(putKey, put); // 将Put添加到写集
    Scan scan = // 准备带LIKE条件的跨分区扫描操作
        Scan.newBuilder(prepareCrossPartitionScan()) // 基于prepareCrossPartitionScan创建
            .clearConditions() // 清除条件
            .where(ConditionBuilder.column(ANY_NAME_3).isLikeText("text%")) // 设置LIKE条件
            .and(ConditionBuilder.column(ANY_NAME_4).isNotLikeText("text")) // 设置AND NOT LIKE条件
            .build(); // 构建Scan对象

    // Act // 执行被测试的操作
    Throwable thrown = catchThrowable(() -> snapshot.verifyNoOverlap(scan, Collections.emptyMap())); // 验证无重叠

    // Assert // 验证结果
    assertThat(thrown).isInstanceOf(IllegalArgumentException.class); // 验证异常类型
  }

  @Test // 测试注解
  public void
      verifyNoOverlap_CrossPartitionScanGivenAndNewPutInSameTableButConditionNotMatch_ShouldNotThrowException() { // 测试验证无重叠时跨分区扫描与同一表中条件不匹配的新Put不重叠不应抛出异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象
    Put put = preparePut(); // 准备Put操作
    Snapshot.Key putKey = new Snapshot.Key(put); // 创建Put键
    snapshot.putIntoWriteSet(putKey, put); // 将Put添加到写集
    Scan scan = // 准备带OR条件的跨分区扫描操作
        Scan.newBuilder(prepareCrossPartitionScan()) // 基于prepareCrossPartitionScan创建
            .clearConditions() // 清除条件
            .where(ConditionBuilder.column(ANY_NAME_4).isEqualToText(ANY_TEXT_1)) // 设置第一个条件
            .or(ConditionBuilder.column(ANY_NAME_5).isEqualToText(ANY_TEXT_1)) // 设置OR条件
            .build(); // 构建Scan对象

    // Act // 执行被测试的操作
    Throwable thrown = catchThrowable(() -> snapshot.verifyNoOverlap(scan, Collections.emptyMap())); // 验证无重叠

    // Assert // 验证结果
    assertThat(thrown).doesNotThrowAnyException(); // 验证不抛出异常
  }

  @Test // 测试注解
  public void
      verifyNoOverlap_CrossPartitionScanWithoutConjunctionGivenAndNewPutInSameTable_ShouldThrowException() { // 测试验证无重叠时无条件的跨分区扫描与同一表中的新Put重叠应抛出异常
    // Arrange // 准备测试数据
    snapshot = prepareSnapshot(Isolation.SERIALIZABLE); // 准备快照对象
    Put put = preparePutWithIntColumns(); // 准备包含整数列的Put操作
    Snapshot.Key putKey = new Snapshot.Key(put); // 创建Put键
    snapshot.putIntoWriteSet(putKey, put); // 将Put添加到写集
    Scan scan = Scan.newBuilder(prepareCrossPartitionScan()).clearConditions().build(); // 创建无条件的跨分区扫描

    // Act // 执行被测试的操作
    Throwable thrown = catchThrowable(() -> snapshot.verifyNoOverlap(scan, Collections.emptyMap())); // 验证无重叠

    // Assert // 验证结果
    assertThat(thrown).isInstanceOf(IllegalArgumentException.class); // 验证异常类型
  }
}