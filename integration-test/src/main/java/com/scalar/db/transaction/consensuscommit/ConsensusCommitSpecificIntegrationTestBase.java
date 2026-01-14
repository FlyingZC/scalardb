package com.scalar.db.transaction.consensuscommit;

import static com.scalar.db.api.ConditionBuilder.column;
import static com.scalar.db.api.ConditionBuilder.updateIf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.google.common.collect.Sets;
import com.scalar.db.api.Consistency;
import com.scalar.db.api.Delete;
import com.scalar.db.api.DistributedStorage;
import com.scalar.db.api.DistributedStorageAdmin;
import com.scalar.db.api.DistributedTransaction;
import com.scalar.db.api.Get;
import com.scalar.db.api.Insert;
import com.scalar.db.api.Put;
import com.scalar.db.api.Result;
import com.scalar.db.api.Scan;
import com.scalar.db.api.Selection;
import com.scalar.db.api.StorageInfo;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.api.TransactionCrudOperable;
import com.scalar.db.api.TransactionManagerCrudOperable;
import com.scalar.db.api.TransactionState;
import com.scalar.db.api.Update;
import com.scalar.db.api.Upsert;
import com.scalar.db.common.DecoratedDistributedTransaction;
import com.scalar.db.common.StorageInfoProvider;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.exception.transaction.CommitConflictException;
import com.scalar.db.exception.transaction.CommitException;
import com.scalar.db.exception.transaction.CrudConflictException;
import com.scalar.db.exception.transaction.CrudException;
import com.scalar.db.exception.transaction.PreparationConflictException;
import com.scalar.db.exception.transaction.RollbackException;
import com.scalar.db.exception.transaction.TransactionException;
import com.scalar.db.exception.transaction.UnknownTransactionStatusException;
import com.scalar.db.io.DataType;
import com.scalar.db.io.Key;
import com.scalar.db.service.StorageFactory;
import com.scalar.db.transaction.consensuscommit.CoordinatorGroupCommitter.CoordinatorGroupCommitKeyManipulator;
import com.scalar.db.util.groupcommit.GroupCommitKeyManipulator.Keys;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.condition.EnabledIf;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

@SuppressWarnings("UseCorrectAssertInTests") // 83
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public abstract class ConsensusCommitSpecificIntegrationTestBase { // ConsensusCommit特定集成测试基类,用于测试共识提交协议的各种场景和边界情况

  private static final String TEST_NAME = "cc"; // 测试名称标识符
  private static final String NAMESPACE_BASE_NAME = "int_test_"; // 命名空间基础名称前缀
  private static final String TABLE_1 = "test_table1"; // 第一个测试表名称
  private static final String TABLE_2 = "test_table2"; // 第二个测试表名称
  protected static final String ACCOUNT_ID = "account_id"; // 账户ID列名(分区键)
  protected static final String ACCOUNT_TYPE = "account_type"; // 账户类型列名(聚类键)
  protected static final String BALANCE = "balance"; // 余额列名
  protected static final String SOME_COLUMN = "some_column"; // 94
  private static final int INITIAL_BALANCE = 1000; // 初始余额常量
  private static final int NEW_BALANCE = 2000; // 更新后的余额常量
  private static final int NUM_ACCOUNTS = 4; // 测试账户数量
  private static final int NUM_TYPES = 4; // 每个账户的类型数量
  private static final String ANY_ID_1 = "id1"; // 任意事务ID1
  private static final String ANY_ID_2 = "id2"; // 任意事务ID2

  private DistributedStorage originalStorage; // 原始存储实例,用于直接操作底层存储
  private DistributedStorageAdmin admin; // 存储管理器,用于创建和删除表
  private DatabaseConfig databaseConfig; // 数据库配置对象
  private ConsensusCommitConfig consensusCommitConfig; // 共识提交协议配置
  private ConsensusCommitAdmin consensusCommitAdmin; // 共识提交管理器,用于管理事务元数据表
  protected String namespace1; // 第一个测试命名空间
  protected String namespace2; // 第二个测试命名空间
  private ParallelExecutor parallelExecutor; // 并行执行器,用于并行执行操作

  private DistributedStorage storage; // 存储实例(可能是Mockito spy对象,用于验证调用)
  private Coordinator coordinator; // 协调器(可能是Mockito spy对象,用于管理事务状态)
  private RecoveryHandler recovery; // 恢复处理器(可能是Mockito spy对象,用于处理事务恢复)
  private RecoveryExecutor recoveryExecutor; // 恢复执行器,执行事务恢复逻辑
  private CommitHandler commit; // 提交处理器(可能是Mockito spy对象,用于处理提交逻辑)
  @Nullable private CoordinatorGroupCommitter groupCommitter; // 组提交器,用于批量提交优化

  @BeforeAll
  void beforeAll() throws Exception { // 所有测试前的初始化方法,创建表和管理器
    String testName = getTestName(); // 120
    initialize(testName); // 121

    namespace1 = getNamespaceBaseName() + testName + "1"; // 123
    namespace2 = getNamespaceBaseName() + testName + "2"; // 124

    Properties properties = getProperties(testName); // 126

    // Add testName as a coordinator namespace suffix
    ConsensusCommitTestUtils.addSuffixToCoordinatorNamespace(properties, testName); // 129

    StorageFactory factory = StorageFactory.create(properties); // 131
    admin = factory.getStorageAdmin(); // 132
    databaseConfig = new DatabaseConfig(properties); // 133
    consensusCommitConfig = new ConsensusCommitConfig(databaseConfig); // 134
    consensusCommitAdmin = new ConsensusCommitAdmin(admin, consensusCommitConfig, false); // 135
    createTables(); // 136
    originalStorage = factory.getStorage(); // 137
    parallelExecutor = new ParallelExecutor(consensusCommitConfig); // 138
  } // 139

  protected void initialize(String testName) throws Exception {} // 初始化方法,子类可以重写以添加额外的初始化逻辑

  protected String getTestName() { // 获取当前测试名称
    return TEST_NAME; // 144
  } // 145

  protected abstract Properties getProperties(String testName); // 获取测试属性配置(如JDBC连接信息),由具体存储实现类提供

  protected String getNamespaceBaseName() { // 获取命名空间基础名称
    return NAMESPACE_BASE_NAME; // 150
  } // 151

  protected TableMetadata getTableMetadata() { // 获取测试表的元数据定义
    return TableMetadata.newBuilder() // 154
        .addColumn(ACCOUNT_ID, DataType.INT) // 155
        .addColumn(ACCOUNT_TYPE, DataType.INT) // 156
        .addColumn(BALANCE, DataType.INT) // 157
        .addColumn(SOME_COLUMN, DataType.TEXT) // 158
        .addPartitionKey(ACCOUNT_ID) // 159
        .addClusteringKey(ACCOUNT_TYPE) // 160
        .addSecondaryIndex(BALANCE) // 161
        .build(); // 162
  } // 163

  private void createTables() throws ExecutionException { // 创建测试所需的表和命名空间
    Map<String, String> options = getCreationOptions(); // 166
    consensusCommitAdmin.createCoordinatorTables(true, options); // 167
    consensusCommitAdmin.createNamespace(namespace1, true, options); // 168
    consensusCommitAdmin.createTable(namespace1, TABLE_1, getTableMetadata(), true, options); // 169
    consensusCommitAdmin.createNamespace(namespace2, true, options); // 170
    consensusCommitAdmin.createTable(namespace2, TABLE_2, getTableMetadata(), true, options); // 171
  } // 172

  protected Map<String, String> getCreationOptions() { // 获取表创建选项,子类可以重写以添加存储特定的选项
    return Collections.emptyMap(); // 175
  } // 176

  @BeforeEach
  void setUp() throws Exception { // 每个测试前的设置方法,清空表数据
    truncateTables(); // 180
  } // 181

  @AfterEach
  public void tearDown() { // 184
    recoveryExecutor.close(); // 185
    if (groupCommitter != null) { // 186
      groupCommitter.close(); // 187
    } // 188
  } // 189

  private void truncateTables() throws ExecutionException { // 清空所有测试表的数据
    consensusCommitAdmin.truncateTable(namespace1, TABLE_1); // 192
    consensusCommitAdmin.truncateTable(namespace2, TABLE_2); // 193
    consensusCommitAdmin.truncateCoordinatorTables(); // 194
  } // 195

  @AfterAll
  void afterAll() throws Exception { // 所有测试后的清理方法,删除表和关闭资源
    dropTables(); // 199
    consensusCommitAdmin.close(); // 200
    originalStorage.close(); // 201
    parallelExecutor.close(); // 202
  } // 203

  private void dropTables() throws ExecutionException { // 删除所有测试表和命名空间
    consensusCommitAdmin.dropTable(namespace1, TABLE_1); // 206
    consensusCommitAdmin.dropNamespace(namespace1); // 207
    consensusCommitAdmin.dropTable(namespace2, TABLE_2); // 208
    consensusCommitAdmin.dropNamespace(namespace2); // 209
    consensusCommitAdmin.dropCoordinatorTables(); // 210
  } // 211

  @Test
  void begin_CorrectTransactionIdGiven_ShouldNotThrowAnyExceptions() { // 214
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(Isolation.SNAPSHOT); // 216

    // Act Assert
    assertThatCode( // 219
            () -> { // 220
              DistributedTransaction transaction = manager.begin(ANY_ID_1); // 221
              transaction.commit(); // 222
            }) // 223
        .doesNotThrowAnyException(); // 224
  } // 225

  @Test
  void begin_EmptyTransactionIdGiven_ShouldThrowIllegalArgumentException() { // 228
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(Isolation.SNAPSHOT); // 230

    // Act Assert
    assertThatThrownBy(() -> manager.begin("")).isInstanceOf(IllegalArgumentException.class); // 233
  } // 234

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyMode") // 237
  void get_GetGivenForCommittedRecord_ShouldReturnRecord(Isolation isolation, boolean readOnly) // 238
      throws TransactionException, CoordinatorException { // 239
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 241
    populateRecord(manager, namespace1, TABLE_1); // 242
    reset(coordinator); // 243
    DistributedTransaction transaction = begin(manager, readOnly); // 244
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 245

    // Act
    Optional<Result> result = transaction.get(get); // 248
    transaction.commit(); // 249

    // Assert
    assertThat(result.isPresent()).isTrue(); // 252
    assertThat(result.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 253
    assertThat(result.get().getInt(ACCOUNT_TYPE)).isEqualTo(0); // 254
    assertThat(result.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 255
    assertThat(((TransactionResult) ((FilteredResult) result.get()).getOriginalResult()).getState()) // 256
        .isEqualTo(TransactionState.COMMITTED); // 257

    // commit-state should not occur for read-only transactions
    verify(coordinator, never()).putState(any(Coordinator.State.class)); // 260
  } // 261

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyMode") // 264
  void scan_ScanGivenForCommittedRecords_ShouldReturnRecords(Isolation isolation, boolean readOnly) // 265
      throws TransactionException, CoordinatorException { // 266
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 268
    populateRecords(manager, namespace1, TABLE_1); // 269
    reset(coordinator); // 270
    DistributedTransaction transaction = begin(manager, readOnly); // 271
    Scan scan = prepareScan(0, namespace1, TABLE_1); // 272

    // Act
    List<Result> results = transaction.scan(scan); // 275
    transaction.commit(); // 276

    // Assert
    assertThat(results.size()).isEqualTo(4); // 279
    assertThat(results.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 280
    assertThat(results.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(0); // 281
    assertThat(results.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 282
    assertThat( // 283
            ((TransactionResult) ((FilteredResult) results.get(0)).getOriginalResult()).getState()) // 284
        .isEqualTo(TransactionState.COMMITTED); // 285
    assertThat(results.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 286
    assertThat(results.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 287
    assertThat(results.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 288
    assertThat( // 289
            ((TransactionResult) ((FilteredResult) results.get(1)).getOriginalResult()).getState()) // 290
        .isEqualTo(TransactionState.COMMITTED); // 291
    assertThat(results.get(2).getInt(ACCOUNT_ID)).isEqualTo(0); // 292
    assertThat(results.get(2).getInt(ACCOUNT_TYPE)).isEqualTo(2); // 293
    assertThat(results.get(2).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 294
    assertThat( // 295
            ((TransactionResult) ((FilteredResult) results.get(2)).getOriginalResult()).getState()) // 296
        .isEqualTo(TransactionState.COMMITTED); // 297
    assertThat(results.get(3).getInt(ACCOUNT_ID)).isEqualTo(0); // 298
    assertThat(results.get(3).getInt(ACCOUNT_TYPE)).isEqualTo(3); // 299
    assertThat(results.get(3).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 300
    assertThat( // 301
            ((TransactionResult) ((FilteredResult) results.get(3)).getOriginalResult()).getState()) // 302
        .isEqualTo(TransactionState.COMMITTED); // 303

    // commit-state should not occur for read-only transactions
    verify(coordinator, never()).putState(any(Coordinator.State.class)); // 306
  } // 307

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyMode") // 310
  void getScanner_ScanGivenForCommittedRecords_ShouldReturnRecords( // 311
      Isolation isolation, boolean readOnly) throws TransactionException, CoordinatorException { // 312
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 314
    populateRecords(manager, namespace1, TABLE_1); // 315
    reset(coordinator); // 316
    DistributedTransaction transaction = begin(manager, readOnly); // 317
    Scan scan = prepareScan(0, namespace1, TABLE_1); // 318

    // Act Assert
    TransactionCrudOperable.Scanner scanner = transaction.getScanner(scan); // 321

    Optional<Result> result = scanner.one(); // 323
    assertThat(result.isPresent()).isTrue(); // 324
    assertThat(result.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 325
    assertThat(result.get().getInt(ACCOUNT_TYPE)).isEqualTo(0); // 326
    assertThat(result.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 327
    assertThat(((TransactionResult) ((FilteredResult) result.get()).getOriginalResult()).getState()) // 328
        .isEqualTo(TransactionState.COMMITTED); // 329

    result = scanner.one(); // 331
    assertThat(result.isPresent()).isTrue(); // 332
    assertThat(result.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 333
    assertThat(result.get().getInt(ACCOUNT_TYPE)).isEqualTo(1); // 334
    assertThat(result.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 335
    assertThat(((TransactionResult) ((FilteredResult) result.get()).getOriginalResult()).getState()) // 336
        .isEqualTo(TransactionState.COMMITTED); // 337

    result = scanner.one(); // 339
    assertThat(result.isPresent()).isTrue(); // 340
    assertThat(result.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 341
    assertThat(result.get().getInt(ACCOUNT_TYPE)).isEqualTo(2); // 342
    assertThat(result.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 343
    assertThat(((TransactionResult) ((FilteredResult) result.get()).getOriginalResult()).getState()) // 344
        .isEqualTo(TransactionState.COMMITTED); // 345

    result = scanner.one(); // 347
    assertThat(result.isPresent()).isTrue(); // 348
    assertThat(result.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 349
    assertThat(result.get().getInt(ACCOUNT_TYPE)).isEqualTo(3); // 350
    assertThat(result.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 351
    assertThat(((TransactionResult) ((FilteredResult) result.get()).getOriginalResult()).getState()) // 352
        .isEqualTo(TransactionState.COMMITTED); // 353

    assertThat(scanner.one()).isEmpty(); // 355

    scanner.close(); // 357
    transaction.commit(); // 358

    // commit-state should not occur for read-only transactions
    verify(coordinator, never()).putState(any(Coordinator.State.class)); // 361
  } // 362

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyMode") // 365
  void get_CalledTwice_ShouldBehaveCorrectly(Isolation isolation, boolean readOnly) // 366
      throws TransactionException, ExecutionException { // 367
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 369
    populateRecord(manager, namespace1, TABLE_1); // 370
    DistributedTransaction transaction = begin(manager, readOnly); // 371
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 372

    // Act
    Optional<Result> result1 = transaction.get(get); // 375
    Optional<Result> result2 = transaction.get(get); // 376

    transaction.commit(); // 378

    // Assert
    if (isolation == Isolation.READ_COMMITTED) { // 381
      // In READ_COMMITTED isolation, the storage operation should be called twice because every get
      // should be a new read
      verify(storage, times(2)).get(any(Get.class)); // 384
    } else if (isolation == Isolation.SNAPSHOT) { // 385
      // In SNAPSHOT isolation, the storage operation should be called once because the second get
      // should be served from the snapshot
      verify(storage).get(any(Get.class)); // 388
    } else { // 389
      assert isolation == Isolation.SERIALIZABLE; // 390

      // In SERIALIZABLE isolation, the storage operation should be called twice because the second
      // get should be served from the snapshot, but the storage operation should additionally be
      // call the by the validation
      verify(storage, times(2)).get(any(Get.class)); // 395
    } // 396

    assertThat(result1.isPresent()).isTrue(); // 398
    assertThat(result1.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 399
    assertThat(result1.get().getInt(ACCOUNT_TYPE)).isEqualTo(0); // 400
    assertThat(result1.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 401

    assertThat(result1).isEqualTo(result2); // 403
  } // 404

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyMode") // 407
  void get_CalledTwiceAndAnotherTransactionCommitsInBetween_ShouldBehaveCorrectly( // 408
      Isolation isolation, boolean readOnly) throws TransactionException, ExecutionException { // 409
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 411
    populateRecord(manager, namespace1, TABLE_1); // 412
    DistributedTransaction transaction = begin(manager, readOnly); // 413
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 414

    // Act
    Optional<Result> result1 = transaction.get(get); // 417

    // The record updated by another transaction
    int updatedBalance = 100; // 420
    manager.update( // 421
        Update.newBuilder() // 422
            .namespace(namespace1) // 423
            .table(TABLE_1) // 424
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 425
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 426
            .intValue(BALANCE, updatedBalance) // 427
            .build()); // 428

    Optional<Result> result2 = transaction.get(get); // 430

    // Assert
    if (isolation == Isolation.READ_COMMITTED) { // 433
      // In READ_COMMITTED isolation

      transaction.commit(); // 436

      // The storage operation should be called three times: twice for the get by this transaction
      // and once for the update by another transaction
      verify(storage, times(3)).get(any(Get.class)); // 440

      // The second record should be the updated one
      assertThat(result1.isPresent()).isTrue(); // 443
      assertThat(result1.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 444
      assertThat(result1.get().getInt(ACCOUNT_TYPE)).isEqualTo(0); // 445
      assertThat(result1.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 446

      assertThat(result2.isPresent()).isTrue(); // 448
      assertThat(result2.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 449
      assertThat(result2.get().getInt(ACCOUNT_TYPE)).isEqualTo(0); // 450
      assertThat(result2.get().getInt(BALANCE)).isEqualTo(updatedBalance); // 451
    } else if (isolation == Isolation.SNAPSHOT) { // 452
      // In SNAPSHOT isolation

      transaction.commit(); // 455

      // The storage operation should be called twice: once for the get by this transaction and
      // once for the update by another transaction
      verify(storage, times(2)).get(any(Get.class)); // 459

      // The first record should be the same as the second because the second
      // should be returned from the snapshot
      assertThat(result1.isPresent()).isTrue(); // 463
      assertThat(result1.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 464
      assertThat(result1.get().getInt(ACCOUNT_TYPE)).isEqualTo(0); // 465
      assertThat(result1.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 466

      assertThat(result1).isEqualTo(result2); // 468
    } else { // 469
      assert isolation == Isolation.SERIALIZABLE; // 470

      // In SERIALIZABLE isolation, an anti-dependency should be detected
      assertThatThrownBy(transaction::commit).isInstanceOf(CommitConflictException.class); // 473
    } // 474
  } // 475

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyMode") // 478
  void scan_CalledTwice_ShouldBehaveCorrectly(Isolation isolation, boolean readOnly) // 479
      throws TransactionException, ExecutionException { // 480
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 482
    populateRecords(manager, namespace1, TABLE_1); // 483
    DistributedTransaction transaction = begin(manager, readOnly); // 484
    Scan scan = prepareScan(0, namespace1, TABLE_1); // 485

    // Act
    List<Result> result1 = transaction.scan(scan); // 488
    List<Result> result2 = transaction.scan(scan); // 489
    transaction.commit(); // 490

    // Assert
    if (isolation == Isolation.READ_COMMITTED) { // 493
      // In READ_COMMITTED isolation, the storage operation should be called twice because every
      // scan should be a new read
      verify(storage, times(2)).scan(any(Scan.class)); // 496
    } else if (isolation == Isolation.SNAPSHOT) { // 497
      // In SNAPSHOT isolation, the storage operation should be called once because the second scan
      // should be served from the snapshot
      verify(storage).scan(any(Scan.class)); // 500
    } else { // 501
      assert isolation == Isolation.SERIALIZABLE; // 502

      // In SERIALIZABLE isolation, the storage operation should be called twice because the second
      // scan should be served from the snapshot, but the storage operation should additionally be
      // call the by the validation
      verify(storage, times(2)).scan(any(Scan.class)); // 507
    } // 508

    assertThat(result1).hasSize(4); // 510
    assertThat(result1.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 511
    assertThat(result1.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(0); // 512
    assertThat(result1.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 513
    assertThat( // 514
            ((TransactionResult) ((FilteredResult) result1.get(0)).getOriginalResult()).getState()) // 515
        .isEqualTo(TransactionState.COMMITTED); // 516
    assertThat(result1.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 517
    assertThat(result1.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 518
    assertThat(result1.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 519
    assertThat( // 520
            ((TransactionResult) ((FilteredResult) result1.get(1)).getOriginalResult()).getState()) // 521
        .isEqualTo(TransactionState.COMMITTED); // 522
    assertThat(result1.get(2).getInt(ACCOUNT_ID)).isEqualTo(0); // 523
    assertThat(result1.get(2).getInt(ACCOUNT_TYPE)).isEqualTo(2); // 524
    assertThat(result1.get(2).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 525
    assertThat( // 526
            ((TransactionResult) ((FilteredResult) result1.get(2)).getOriginalResult()).getState()) // 527
        .isEqualTo(TransactionState.COMMITTED); // 528
    assertThat(result1.get(3).getInt(ACCOUNT_ID)).isEqualTo(0); // 529
    assertThat(result1.get(3).getInt(ACCOUNT_TYPE)).isEqualTo(3); // 530
    assertThat(result1.get(3).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 531
    assertThat( // 532
            ((TransactionResult) ((FilteredResult) result1.get(3)).getOriginalResult()).getState()) // 533
        .isEqualTo(TransactionState.COMMITTED); // 534

    assertThat(result1).isEqualTo(result2); // 536
  } // 537

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyMode") // 540
  void scan_CalledTwiceAndAnotherTransactionUpdatesRecordInBetween_ShouldBehaveCorrectly( // 541
      Isolation isolation, boolean readOnly) throws TransactionException, ExecutionException { // 542
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 544
    populateRecords(manager, namespace1, TABLE_1); // 545
    DistributedTransaction transaction = begin(manager, readOnly); // 546
    Scan scan = prepareScan(0, namespace1, TABLE_1); // 547

    // Act
    List<Result> result1 = transaction.scan(scan); // 550

    // The record updated by another transaction
    int updatedBalance = 100; // 553
    manager.update( // 554
        Update.newBuilder() // 555
            .namespace(namespace1) // 556
            .table(TABLE_1) // 557
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 558
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 559
            .intValue(BALANCE, updatedBalance) // 560
            .build()); // 561

    List<Result> result2 = transaction.scan(scan); // 563

    // Assert
    if (isolation == Isolation.READ_COMMITTED) { // 566
      // In READ_COMMITTED isolation

      transaction.commit(); // 569

      // The storage operation should be called twice because every scan should be a new read
      verify(storage, times(2)).scan(any(Scan.class)); // 572

      assertThat(result1).hasSize(4); // 574
      assertThat(result1.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 575
      assertThat(result1.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(0); // 576
      assertThat(result1.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 577
      assertThat( // 578
              ((TransactionResult) ((FilteredResult) result1.get(0)).getOriginalResult()) // 579
                  .getState()) // 580
          .isEqualTo(TransactionState.COMMITTED); // 581
      assertThat(result1.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 582
      assertThat(result1.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 583
      assertThat(result1.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 584
      assertThat( // 585
              ((TransactionResult) ((FilteredResult) result1.get(1)).getOriginalResult()) // 586
                  .getState()) // 587
          .isEqualTo(TransactionState.COMMITTED); // 588
      assertThat(result1.get(2).getInt(ACCOUNT_ID)).isEqualTo(0); // 589
      assertThat(result1.get(2).getInt(ACCOUNT_TYPE)).isEqualTo(2); // 590
      assertThat(result1.get(2).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 591
      assertThat( // 592
              ((TransactionResult) ((FilteredResult) result1.get(2)).getOriginalResult()) // 593
                  .getState()) // 594
          .isEqualTo(TransactionState.COMMITTED); // 595
      assertThat(result1.get(3).getInt(ACCOUNT_ID)).isEqualTo(0); // 596
      assertThat(result1.get(3).getInt(ACCOUNT_TYPE)).isEqualTo(3); // 597
      assertThat(result1.get(3).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 598
      assertThat( // 599
              ((TransactionResult) ((FilteredResult) result1.get(3)).getOriginalResult()) // 600
                  .getState()) // 601
          .isEqualTo(TransactionState.COMMITTED); // 602

      // The update record should be returned by the second scan
      assertThat(result2).hasSize(4); // 605
      assertThat(result2.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 606
      assertThat(result2.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(0); // 607
      assertThat(result2.get(0).getInt(BALANCE)).isEqualTo(100); // 608
      assertThat( // 609
              ((TransactionResult) ((FilteredResult) result2.get(0)).getOriginalResult()) // 610
                  .getState()) // 611
          .isEqualTo(TransactionState.COMMITTED); // 612
      assertThat(result2.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 613
      assertThat(result2.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 614
      assertThat(result2.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 615
      assertThat( // 616
              ((TransactionResult) ((FilteredResult) result2.get(1)).getOriginalResult()) // 617
                  .getState()) // 618
          .isEqualTo(TransactionState.COMMITTED); // 619
      assertThat(result2.get(2).getInt(ACCOUNT_ID)).isEqualTo(0); // 620
      assertThat(result2.get(2).getInt(ACCOUNT_TYPE)).isEqualTo(2); // 621
      assertThat(result2.get(2).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 622
      assertThat( // 623
              ((TransactionResult) ((FilteredResult) result2.get(2)).getOriginalResult()) // 624
                  .getState()) // 625
          .isEqualTo(TransactionState.COMMITTED); // 626
      assertThat(result2.get(3).getInt(ACCOUNT_ID)).isEqualTo(0); // 627
      assertThat(result2.get(3).getInt(ACCOUNT_TYPE)).isEqualTo(3); // 628
      assertThat(result2.get(3).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 629
      assertThat( // 630
              ((TransactionResult) ((FilteredResult) result2.get(3)).getOriginalResult()) // 631
                  .getState()) // 632
          .isEqualTo(TransactionState.COMMITTED); // 633
    } else if (isolation == Isolation.SNAPSHOT) { // 634
      // In SNAPSHOT isolation

      transaction.commit(); // 637

      // The storage operation should be called once because the second scan should be served from
      // the snapshot
      verify(storage).scan(any(Scan.class)); // 641

      assertThat(result1).hasSize(4); // 643
      assertThat(result1.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 644
      assertThat(result1.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(0); // 645
      assertThat(result1.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 646
      assertThat( // 647
              ((TransactionResult) ((FilteredResult) result1.get(0)).getOriginalResult()) // 648
                  .getState()) // 649
          .isEqualTo(TransactionState.COMMITTED); // 650
      assertThat(result1.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 651
      assertThat(result1.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 652
      assertThat(result1.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 653
      assertThat( // 654
              ((TransactionResult) ((FilteredResult) result1.get(1)).getOriginalResult()) // 655
                  .getState()) // 656
          .isEqualTo(TransactionState.COMMITTED); // 657
      assertThat(result1.get(2).getInt(ACCOUNT_ID)).isEqualTo(0); // 658
      assertThat(result1.get(2).getInt(ACCOUNT_TYPE)).isEqualTo(2); // 659
      assertThat(result1.get(2).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 660
      assertThat( // 661
              ((TransactionResult) ((FilteredResult) result1.get(2)).getOriginalResult()) // 662
                  .getState()) // 663
          .isEqualTo(TransactionState.COMMITTED); // 664
      assertThat(result1.get(3).getInt(ACCOUNT_ID)).isEqualTo(0); // 665
      assertThat(result1.get(3).getInt(ACCOUNT_TYPE)).isEqualTo(3); // 666
      assertThat(result1.get(3).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 667
      assertThat( // 668
              ((TransactionResult) ((FilteredResult) result1.get(3)).getOriginalResult()) // 669
                  .getState()) // 670
          .isEqualTo(TransactionState.COMMITTED); // 671

      // The same result should as the first scan should be returned by the second scan
      assertThat(result1).isEqualTo(result2); // 674
    } else { // 675
      assert isolation == Isolation.SERIALIZABLE; // 676

      // In SERIALIZABLE isolation, an anti-dependency should be detected
      assertThatThrownBy(transaction::commit).isInstanceOf(CommitConflictException.class); // 679
    } // 680
  } // 681

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyMode") // 684
  void scan_CalledTwiceAndAnotherTransactionInsertsRecordInBetween_ShouldBehaveCorrectly( // 685
      Isolation isolation, boolean readOnly) throws TransactionException, ExecutionException { // 686
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 688
    manager.mutate( // 689
        Arrays.asList( // 690
            Insert.newBuilder() // 691
                .namespace(namespace1) // 692
                .table(TABLE_1) // 693
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 694
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 695
                .intValue(BALANCE, INITIAL_BALANCE) // 696
                .build(), // 697
            Insert.newBuilder() // 698
                .namespace(namespace1) // 699
                .table(TABLE_1) // 700
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 701
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 2)) // 702
                .intValue(BALANCE, INITIAL_BALANCE) // 703
                .build())); // 704

    DistributedTransaction transaction = begin(manager, readOnly); // 706
    Scan scan = prepareScan(0, namespace1, TABLE_1); // 707

    // Act
    List<Result> result1 = transaction.scan(scan); // 710

    // The record inserted by another transaction
    manager.insert( // 713
        Insert.newBuilder() // 714
            .namespace(namespace1) // 715
            .table(TABLE_1) // 716
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 717
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 718
            .intValue(BALANCE, INITIAL_BALANCE) // 719
            .build()); // 720

    List<Result> result2 = transaction.scan(scan); // 722

    // Assert
    if (isolation == Isolation.READ_COMMITTED) { // 725
      // In READ_COMMITTED isolation

      transaction.commit(); // 728

      // The storage operation should be called twice because every scan should be a new read
      verify(storage, times(2)).scan(any(Scan.class)); // 731

      assertThat(result1).hasSize(2); // 733
      assertThat(result1.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 734
      assertThat(result1.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 735
      assertThat(result1.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 736
      assertThat( // 737
              ((TransactionResult) ((FilteredResult) result1.get(1)).getOriginalResult()) // 738
                  .getState()) // 739
          .isEqualTo(TransactionState.COMMITTED); // 740
      assertThat(result1.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 741
      assertThat(result1.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(2); // 742
      assertThat(result1.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 743

      // The inserted record should be returned by the second scan
      assertThat(result2).hasSize(3); // 746
      assertThat(result2.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 747
      assertThat(result2.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(0); // 748
      assertThat(result2.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 749
      assertThat( // 750
              ((TransactionResult) ((FilteredResult) result2.get(0)).getOriginalResult()) // 751
                  .getState()) // 752
          .isEqualTo(TransactionState.COMMITTED); // 753
      assertThat(result2.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 754
      assertThat(result2.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 755
      assertThat(result2.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 756
      assertThat( // 757
              ((TransactionResult) ((FilteredResult) result2.get(1)).getOriginalResult()) // 758
                  .getState()) // 759
          .isEqualTo(TransactionState.COMMITTED); // 760
      assertThat(result2.get(2).getInt(ACCOUNT_ID)).isEqualTo(0); // 761
      assertThat(result2.get(2).getInt(ACCOUNT_TYPE)).isEqualTo(2); // 762
      assertThat(result2.get(2).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 763
      assertThat( // 764
              ((TransactionResult) ((FilteredResult) result2.get(2)).getOriginalResult()) // 765
                  .getState()) // 766
          .isEqualTo(TransactionState.COMMITTED); // 767
    } else if (isolation == Isolation.SNAPSHOT) { // 768
      // In SNAPSHOT isolation

      transaction.commit(); // 771

      // The storage operation should be called once because the second scan should be served from
      // the snapshot
      verify(storage).scan(any(Scan.class)); // 775

      assertThat(result1).hasSize(2); // 777
      assertThat(result1.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 778
      assertThat(result1.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 779
      assertThat(result1.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 780
      assertThat( // 781
              ((TransactionResult) ((FilteredResult) result1.get(1)).getOriginalResult()) // 782
                  .getState()) // 783
          .isEqualTo(TransactionState.COMMITTED); // 784
      assertThat(result1.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 785
      assertThat(result1.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(2); // 786
      assertThat(result1.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 787

      // The same result should as the first scan should be returned by the second scan
      assertThat(result1).isEqualTo(result2); // 790
    } else { // 791
      assert isolation == Isolation.SERIALIZABLE; // 792

      // In SERIALIZABLE isolation, an anti-dependency should be detected
      assertThatThrownBy(transaction::commit).isInstanceOf(CommitConflictException.class); // 795
    } // 796
  } // 797

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyMode") // 800
  void getScanner_CalledTwice_ShouldBehaveCorrectly(Isolation isolation, boolean readOnly) // 801
      throws TransactionException, ExecutionException { // 802
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 804
    populateRecords(manager, namespace1, TABLE_1); // 805
    DistributedTransaction transaction = begin(manager, readOnly); // 806
    Scan scan = prepareScan(0, namespace1, TABLE_1); // 807

    // Act Assert
    TransactionCrudOperable.Scanner scanner1 = transaction.getScanner(scan); // 810

    Optional<Result> result = scanner1.one(); // 812
    assertThat(result.isPresent()).isTrue(); // 813
    assertThat(result.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 814
    assertThat(result.get().getInt(ACCOUNT_TYPE)).isEqualTo(0); // 815
    assertThat(result.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 816
    assertThat(((TransactionResult) ((FilteredResult) result.get()).getOriginalResult()).getState()) // 817
        .isEqualTo(TransactionState.COMMITTED); // 818

    result = scanner1.one(); // 820
    assertThat(result.isPresent()).isTrue(); // 821
    assertThat(result.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 822
    assertThat(result.get().getInt(ACCOUNT_TYPE)).isEqualTo(1); // 823
    assertThat(result.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 824
    assertThat(((TransactionResult) ((FilteredResult) result.get()).getOriginalResult()).getState()) // 825
        .isEqualTo(TransactionState.COMMITTED); // 826

    result = scanner1.one(); // 828
    assertThat(result.isPresent()).isTrue(); // 829
    assertThat(result.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 830
    assertThat(result.get().getInt(ACCOUNT_TYPE)).isEqualTo(2); // 831
    assertThat(result.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 832
    assertThat(((TransactionResult) ((FilteredResult) result.get()).getOriginalResult()).getState()) // 833
        .isEqualTo(TransactionState.COMMITTED); // 834

    result = scanner1.one(); // 836
    assertThat(result.isPresent()).isTrue(); // 837
    assertThat(result.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 838
    assertThat(result.get().getInt(ACCOUNT_TYPE)).isEqualTo(3); // 839
    assertThat(result.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 840
    assertThat(((TransactionResult) ((FilteredResult) result.get()).getOriginalResult()).getState()) // 841
        .isEqualTo(TransactionState.COMMITTED); // 842

    assertThat(scanner1.one()).isEmpty(); // 844

    scanner1.close(); // 846

    TransactionCrudOperable.Scanner scanner2 = transaction.getScanner(scan); // 848

    result = scanner2.one(); // 850
    assertThat(result.isPresent()).isTrue(); // 851
    assertThat(result.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 852
    assertThat(result.get().getInt(ACCOUNT_TYPE)).isEqualTo(0); // 853
    assertThat(result.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 854
    assertThat(((TransactionResult) ((FilteredResult) result.get()).getOriginalResult()).getState()) // 855
        .isEqualTo(TransactionState.COMMITTED); // 856

    result = scanner2.one(); // 858
    assertThat(result.isPresent()).isTrue(); // 859
    assertThat(result.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 860
    assertThat(result.get().getInt(ACCOUNT_TYPE)).isEqualTo(1); // 861
    assertThat(result.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 862
    assertThat(((TransactionResult) ((FilteredResult) result.get()).getOriginalResult()).getState()) // 863
        .isEqualTo(TransactionState.COMMITTED); // 864

    result = scanner2.one(); // 866
    assertThat(result.isPresent()).isTrue(); // 867
    assertThat(result.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 868
    assertThat(result.get().getInt(ACCOUNT_TYPE)).isEqualTo(2); // 869
    assertThat(result.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 870
    assertThat(((TransactionResult) ((FilteredResult) result.get()).getOriginalResult()).getState()) // 871
        .isEqualTo(TransactionState.COMMITTED); // 872

    result = scanner2.one(); // 874
    assertThat(result.isPresent()).isTrue(); // 875
    assertThat(result.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 876
    assertThat(result.get().getInt(ACCOUNT_TYPE)).isEqualTo(3); // 877
    assertThat(result.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 878
    assertThat(((TransactionResult) ((FilteredResult) result.get()).getOriginalResult()).getState()) // 879
        .isEqualTo(TransactionState.COMMITTED); // 880

    assertThat(scanner2.one()).isEmpty(); // 882

    scanner2.close(); // 884

    transaction.commit(); // 886

    if (isolation == Isolation.READ_COMMITTED) { // 888
      // In READ_COMMITTED isolation, the storage operation should be called twice because every
      // scan should be a new read
      verify(storage, times(2)).scan(any(Scan.class)); // 891
    } else if (isolation == Isolation.SNAPSHOT) { // 892
      // In SNAPSHOT isolation, the storage operation should be called once because the second scan
      // should be served from the snapshot
      verify(storage).scan(any(Scan.class)); // 895
    } else { // 896
      assert isolation == Isolation.SERIALIZABLE; // 897

      // In SERIALIZABLE isolation, the storage operation should be called twice because the second
      // scan should be served from the snapshot, but the storage operation should additionally be
      // call the by the validation
      verify(storage, times(2)).scan(any(Scan.class)); // 902
    } // 903
  } // 904

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyMode") // 907
  void getScanner_CalledTwiceAndAnotherTransactionUpdateRecordInBetween_ShouldBehaveCorrectly( // 908
      Isolation isolation, boolean readOnly) throws TransactionException, ExecutionException { // 909
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 911
    populateRecords(manager, namespace1, TABLE_1); // 912
    DistributedTransaction transaction = begin(manager, readOnly); // 913
    Scan scan = prepareScan(0, namespace1, TABLE_1); // 914

    // Act
    TransactionCrudOperable.Scanner scanner1 = transaction.getScanner(scan); // 917
    List<Result> result1 = scanner1.all(); // 918
    scanner1.close(); // 919

    // The record updated by another transaction
    int updatedBalance = 100; // 922
    manager.update( // 923
        Update.newBuilder() // 924
            .namespace(namespace1) // 925
            .table(TABLE_1) // 926
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 927
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 928
            .intValue(BALANCE, updatedBalance) // 929
            .build()); // 930

    TransactionCrudOperable.Scanner scanner2 = transaction.getScanner(scan); // 932
    List<Result> result2 = scanner2.all(); // 933
    scanner2.close(); // 934

    // Assert
    if (isolation == Isolation.READ_COMMITTED) { // 937
      // In READ_COMMITTED isolation

      transaction.commit(); // 940

      // The storage operation should be called twice because every scan should be a new read
      verify(storage, times(2)).scan(any(Scan.class)); // 943

      assertThat(result1).hasSize(4); // 945
      assertThat(result1.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 946
      assertThat(result1.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(0); // 947
      assertThat(result1.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 948
      assertThat( // 949
              ((TransactionResult) ((FilteredResult) result1.get(0)).getOriginalResult()) // 950
                  .getState()) // 951
          .isEqualTo(TransactionState.COMMITTED); // 952
      assertThat(result1.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 953
      assertThat(result1.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 954
      assertThat(result1.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 955
      assertThat( // 956
              ((TransactionResult) ((FilteredResult) result1.get(1)).getOriginalResult()) // 957
                  .getState()) // 958
          .isEqualTo(TransactionState.COMMITTED); // 959
      assertThat(result1.get(2).getInt(ACCOUNT_ID)).isEqualTo(0); // 960
      assertThat(result1.get(2).getInt(ACCOUNT_TYPE)).isEqualTo(2); // 961
      assertThat(result1.get(2).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 962
      assertThat( // 963
              ((TransactionResult) ((FilteredResult) result1.get(2)).getOriginalResult()) // 964
                  .getState()) // 965
          .isEqualTo(TransactionState.COMMITTED); // 966
      assertThat(result1.get(3).getInt(ACCOUNT_ID)).isEqualTo(0); // 967
      assertThat(result1.get(3).getInt(ACCOUNT_TYPE)).isEqualTo(3); // 968
      assertThat(result1.get(3).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 969
      assertThat( // 970
              ((TransactionResult) ((FilteredResult) result1.get(3)).getOriginalResult()) // 971
                  .getState()) // 972
          .isEqualTo(TransactionState.COMMITTED); // 973

      // The update record should be returned by the second scan
      assertThat(result2).hasSize(4); // 976
      assertThat(result2.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 977
      assertThat(result2.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(0); // 978
      assertThat(result2.get(0).getInt(BALANCE)).isEqualTo(100); // 979
      assertThat( // 980
              ((TransactionResult) ((FilteredResult) result2.get(0)).getOriginalResult()) // 981
                  .getState()) // 982
          .isEqualTo(TransactionState.COMMITTED); // 983
      assertThat(result2.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 984
      assertThat(result2.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 985
      assertThat(result2.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 986
      assertThat( // 987
              ((TransactionResult) ((FilteredResult) result2.get(1)).getOriginalResult()) // 988
                  .getState()) // 989
          .isEqualTo(TransactionState.COMMITTED); // 990
      assertThat(result2.get(2).getInt(ACCOUNT_ID)).isEqualTo(0); // 991
      assertThat(result2.get(2).getInt(ACCOUNT_TYPE)).isEqualTo(2); // 992
      assertThat(result2.get(2).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 993
      assertThat( // 994
              ((TransactionResult) ((FilteredResult) result2.get(2)).getOriginalResult()) // 995
                  .getState()) // 996
          .isEqualTo(TransactionState.COMMITTED); // 997
      assertThat(result2.get(3).getInt(ACCOUNT_ID)).isEqualTo(0); // 998
      assertThat(result2.get(3).getInt(ACCOUNT_TYPE)).isEqualTo(3); // 999
      assertThat(result2.get(3).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 1000
      assertThat( // 1001
              ((TransactionResult) ((FilteredResult) result2.get(3)).getOriginalResult()) // 1002
                  .getState()) // 1003
          .isEqualTo(TransactionState.COMMITTED); // 1004
    } else if (isolation == Isolation.SNAPSHOT) { // 1005
      // In SNAPSHOT isolation

      transaction.commit(); // 1008

      // The storage operation should be called once because the second scan should be served from
      // the snapshot
      verify(storage).scan(any(Scan.class)); // 1012

      assertThat(result1).hasSize(4); // 1014
      assertThat(result1.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 1015
      assertThat(result1.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(0); // 1016
      assertThat(result1.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 1017
      assertThat( // 1018
              ((TransactionResult) ((FilteredResult) result1.get(0)).getOriginalResult()) // 1019
                  .getState()) // 1020
          .isEqualTo(TransactionState.COMMITTED); // 1021
      assertThat(result1.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 1022
      assertThat(result1.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 1023
      assertThat(result1.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 1024
      assertThat( // 1025
              ((TransactionResult) ((FilteredResult) result1.get(1)).getOriginalResult()) // 1026
                  .getState()) // 1027
          .isEqualTo(TransactionState.COMMITTED); // 1028
      assertThat(result1.get(2).getInt(ACCOUNT_ID)).isEqualTo(0); // 1029
      assertThat(result1.get(2).getInt(ACCOUNT_TYPE)).isEqualTo(2); // 1030
      assertThat(result1.get(2).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 1031
      assertThat( // 1032
              ((TransactionResult) ((FilteredResult) result1.get(2)).getOriginalResult()) // 1033
                  .getState()) // 1034
          .isEqualTo(TransactionState.COMMITTED); // 1035
      assertThat(result1.get(3).getInt(ACCOUNT_ID)).isEqualTo(0); // 1036
      assertThat(result1.get(3).getInt(ACCOUNT_TYPE)).isEqualTo(3); // 1037
      assertThat(result1.get(3).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 1038
      assertThat( // 1039
              ((TransactionResult) ((FilteredResult) result1.get(3)).getOriginalResult()) // 1040
                  .getState()) // 1041
          .isEqualTo(TransactionState.COMMITTED); // 1042

      // The same result should as the first scan should be returned by the second scan
      assertThat(result1).isEqualTo(result2); // 1045
    } else { // 1046
      assert isolation == Isolation.SERIALIZABLE; // 1047

      // In SERIALIZABLE isolation, an anti-dependency should be detected
      assertThatThrownBy(transaction::commit).isInstanceOf(CommitConflictException.class); // 1050
    } // 1051
  } // 1052

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyMode") // 1055
  void getScanner_CalledTwiceAndAnotherTransactionInsertsRecordInBetween_ShouldBehaveCorrectly( // 1056
      Isolation isolation, boolean readOnly) throws TransactionException, ExecutionException { // 1057
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 1059
    manager.mutate( // 1060
        Arrays.asList( // 1061
            Insert.newBuilder() // 1062
                .namespace(namespace1) // 1063
                .table(TABLE_1) // 1064
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 1065
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 1066
                .intValue(BALANCE, INITIAL_BALANCE) // 1067
                .build(), // 1068
            Insert.newBuilder() // 1069
                .namespace(namespace1) // 1070
                .table(TABLE_1) // 1071
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 1072
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 2)) // 1073
                .intValue(BALANCE, INITIAL_BALANCE) // 1074
                .build())); // 1075

    DistributedTransaction transaction = begin(manager, readOnly); // 1077
    Scan scan = prepareScan(0, namespace1, TABLE_1); // 1078

    // Act
    TransactionCrudOperable.Scanner scanner1 = transaction.getScanner(scan); // 1081
    List<Result> result1 = scanner1.all(); // 1082
    scanner1.close(); // 1083

    // The record inserted by another transaction
    manager.insert( // 1086
        Insert.newBuilder() // 1087
            .namespace(namespace1) // 1088
            .table(TABLE_1) // 1089
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 1090
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 1091
            .intValue(BALANCE, INITIAL_BALANCE) // 1092
            .build()); // 1093

    TransactionCrudOperable.Scanner scanner2 = transaction.getScanner(scan); // 1095
    List<Result> result2 = scanner2.all(); // 1096
    scanner2.close(); // 1097

    // Assert
    if (isolation == Isolation.READ_COMMITTED) { // 1100
      // In READ_COMMITTED isolation

      transaction.commit(); // 1103

      // The storage operation should be called twice because every scan should be a new read
      verify(storage, times(2)).scan(any(Scan.class)); // 1106

      assertThat(result1).hasSize(2); // 1108
      assertThat(result1.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 1109
      assertThat(result1.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 1110
      assertThat(result1.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 1111
      assertThat( // 1112
              ((TransactionResult) ((FilteredResult) result1.get(1)).getOriginalResult()) // 1113
                  .getState()) // 1114
          .isEqualTo(TransactionState.COMMITTED); // 1115
      assertThat(result1.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 1116
      assertThat(result1.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(2); // 1117
      assertThat(result1.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 1118

      // The inserted record should be returned by the second scan
      assertThat(result2).hasSize(3); // 1121
      assertThat(result2.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 1122
      assertThat(result2.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(0); // 1123
      assertThat(result2.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 1124
      assertThat( // 1125
              ((TransactionResult) ((FilteredResult) result2.get(0)).getOriginalResult()) // 1126
                  .getState()) // 1127
          .isEqualTo(TransactionState.COMMITTED); // 1128
      assertThat(result2.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 1129
      assertThat(result2.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 1130
      assertThat(result2.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 1131
      assertThat( // 1132
              ((TransactionResult) ((FilteredResult) result2.get(1)).getOriginalResult()) // 1133
                  .getState()) // 1134
          .isEqualTo(TransactionState.COMMITTED); // 1135
      assertThat(result2.get(2).getInt(ACCOUNT_ID)).isEqualTo(0); // 1136
      assertThat(result2.get(2).getInt(ACCOUNT_TYPE)).isEqualTo(2); // 1137
      assertThat(result2.get(2).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 1138
      assertThat( // 1139
              ((TransactionResult) ((FilteredResult) result2.get(2)).getOriginalResult()) // 1140
                  .getState()) // 1141
          .isEqualTo(TransactionState.COMMITTED); // 1142
    } else if (isolation == Isolation.SNAPSHOT) { // 1143
      // In SNAPSHOT isolation

      transaction.commit(); // 1146

      // The storage operation should be called once because the second scan should be served from
      // the snapshot
      verify(storage).scan(any(Scan.class)); // 1150

      assertThat(result1).hasSize(2); // 1152
      assertThat(result1.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 1153
      assertThat(result1.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 1154
      assertThat(result1.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 1155
      assertThat( // 1156
              ((TransactionResult) ((FilteredResult) result1.get(1)).getOriginalResult()) // 1157
                  .getState()) // 1158
          .isEqualTo(TransactionState.COMMITTED); // 1159
      assertThat(result1.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 1160
      assertThat(result1.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(2); // 1161
      assertThat(result1.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 1162

      // The same result should as the first scan should be returned by the second scan
      assertThat(result1).isEqualTo(result2); // 1165
    } else { // 1166
      assert isolation == Isolation.SERIALIZABLE; // 1167

      // In SERIALIZABLE isolation, an anti-dependency should be detected
      assertThatThrownBy(transaction::commit).isInstanceOf(CommitConflictException.class); // 1170
    } // 1171
  } // 1172

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyMode") // 1175
  void get_GetGivenForNonExisting_ShouldReturnEmpty(Isolation isolation, boolean readOnly) // 1176
      throws TransactionException { // 1177
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 1179
    populateRecord(manager, namespace1, TABLE_1); // 1180
    DistributedTransaction transaction = begin(manager, readOnly); // 1181
    Get get = prepareGet(0, 4, namespace1, TABLE_1); // 1182

    // Act
    Optional<Result> result = transaction.get(get); // 1185
    transaction.commit(); // 1186

    // Assert
    assertThat(result.isPresent()).isFalse(); // 1189
  } // 1190

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyMode") // 1193
  void scan_ScanGivenForNonExisting_ShouldReturnEmpty(Isolation isolation, boolean readOnly) // 1194
      throws TransactionException { // 1195
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 1197
    populateRecords(manager, namespace1, TABLE_1); // 1198
    DistributedTransaction transaction = begin(manager, readOnly); // 1199
    Scan scan = prepareScan(0, 4, 4, namespace1, TABLE_1); // 1200

    // Act
    List<Result> results = transaction.scan(scan); // 1203
    transaction.commit(); // 1204

    // Assert
    assertThat(results.size()).isEqualTo(0); // 1207
  } // 1208

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyMode") // 1211
  void getScanner_ScanGivenForNonExisting_ShouldReturnEmpty(Isolation isolation, boolean readOnly) // 1212
      throws TransactionException { // 1213
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 1215
    populateRecords(manager, namespace1, TABLE_1); // 1216
    DistributedTransaction transaction = begin(manager, readOnly); // 1217
    Scan scan = prepareScan(0, 4, 4, namespace1, TABLE_1); // 1218

    // Act Assert
    TransactionCrudOperable.Scanner scanner = transaction.getScanner(scan); // 1221
    assertThat(scanner.one()).isEmpty(); // 1222
    scanner.close(); // 1223
    transaction.commit(); // 1224
  } // 1225

  private void // 1227
      selection_SelectionGivenForPreparedWhenCoordinatorStateCommitted_ShouldBehaveCorrectly( // 1228
          Selection s, // 1229
          boolean useScanner, // 1230
          Isolation isolation, // 1231
          boolean readOnly, // 1232
          CommitType commitType) // 1233
          throws ExecutionException, CoordinatorException, TransactionException { // 1234
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 1236
    long current = System.currentTimeMillis(); // 1237
    String ongoingTxId = // 1238
        populatePreparedRecordAndCoordinatorStateRecord( // 1239
            storage, // 1240
            namespace1, // 1241
            TABLE_1, // 1242
            TransactionState.PREPARED, // 1243
            current, // 1244
            TransactionState.COMMITTED, // 1245
            commitType); // 1246
    DistributedTransaction transaction = begin(manager, readOnly); // 1247

    // Act
    TransactionResult result; // 1250
    if (s instanceof Get) { // 1251
      Optional<Result> r = transaction.get((Get) s); // 1252
      assertThat(r).isPresent(); // 1253
      result = (TransactionResult) ((FilteredResult) r.get()).getOriginalResult(); // 1254
    } else { // 1255
      List<Result> results; // 1256
      if (!useScanner) { // 1257
        results = transaction.scan((Scan) s); // 1258
      } else { // 1259
        try (TransactionCrudOperable.Scanner scanner = transaction.getScanner((Scan) s)) { // 1260
          results = scanner.all(); // 1261
        } // 1262
      } // 1263
      assertThat(results.size()).isEqualTo(1); // 1264
      result = (TransactionResult) ((FilteredResult) results.get(0)).getOriginalResult(); // 1265
    } // 1266
    transaction.commit(); // 1267

    waitForRecoveryCompletion(transaction); // 1269

    // Assert
    if (isolation == Isolation.READ_COMMITTED) { // 1272
      // In READ_COMMITTED isolation

      // The rolled backed record should be returned
      assertThat(result.getId()).isEqualTo(ANY_ID_1); // 1276
      assertThat(result.getState()).isEqualTo(TransactionState.COMMITTED); // 1277
      assertThat(result.getVersion()).isEqualTo(1); // 1278
      assertThat(result.getCommittedAt()).isEqualTo(1); // 1279

      if (readOnly) { // 1281
        // In read-only mode, recovery should not occur
        verify(recovery, never()) // 1283
            .recover(any(Selection.class), any(TransactionResult.class), any()); // 1284
        verify(recovery, never()) // 1285
            .rollforwardRecord(any(Selection.class), any(TransactionResult.class)); // 1286
      } else { // 1287
        // In read-write mode, recovery should occur
        verify(recovery).recover(any(Selection.class), any(TransactionResult.class), any()); // 1289
        verify(recovery).rollforwardRecord(any(Selection.class), any(TransactionResult.class)); // 1290
      } // 1291
    } else { // 1292
      // In SNAPSHOT or SERIALIZABLE isolation

      // The rolled forward record should be returned
      assertThat(result.getId()).isEqualTo(ongoingTxId); // 1296
      assertThat(result.getState()).isEqualTo(TransactionState.COMMITTED); // 1297
      assertThat(result.getVersion()).isEqualTo(2); // 1298
      assertThat(result.getCommittedAt()).isGreaterThan(0); // 1299

      // Recovery should occur
      verify(recovery).recover(any(Selection.class), any(TransactionResult.class), any()); // 1302
      verify(recovery).rollforwardRecord(any(Selection.class), any(TransactionResult.class)); // 1303
    } // 1304
  } // 1305

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1308
  void get_GetGivenForPreparedWhenCoordinatorStateCommitted_ShouldBehaveCorrectly( // 1309
      Isolation isolation, boolean readOnly, CommitType commitType) // 1310
      throws ExecutionException, CoordinatorException, TransactionException { // 1311
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 1312
    selection_SelectionGivenForPreparedWhenCoordinatorStateCommitted_ShouldBehaveCorrectly( // 1313
        get, false, isolation, readOnly, commitType); // 1314
  } // 1315

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1318
  void scan_ScanGivenForPreparedWhenCoordinatorStateCommitted_ShouldBehaveCorrectly( // 1319
      Isolation isolation, boolean readOnly, CommitType commitType) // 1320
      throws ExecutionException, CoordinatorException, TransactionException { // 1321
    Scan scan = prepareScan(0, 0, 0, namespace1, TABLE_1); // 1322
    selection_SelectionGivenForPreparedWhenCoordinatorStateCommitted_ShouldBehaveCorrectly( // 1323
        scan, false, isolation, readOnly, commitType); // 1324
  } // 1325

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1328
  void getScanner_ScanGivenForPreparedWhenCoordinatorStateCommitted_ShouldBehaveCorrectly( // 1329
      Isolation isolation, boolean readOnly, CommitType commitType) // 1330
      throws ExecutionException, CoordinatorException, TransactionException { // 1331
    Scan scan = prepareScan(0, 0, 0, namespace1, TABLE_1); // 1332
    selection_SelectionGivenForPreparedWhenCoordinatorStateCommitted_ShouldBehaveCorrectly( // 1333
        scan, true, isolation, readOnly, commitType); // 1334
  } // 1335

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1338
  void scanAll_ScanAllGivenForPreparedWhenCoordinatorStateCommitted_ShouldBehaveCorrectly( // 1339
      Isolation isolation, boolean readOnly, CommitType commitType) // 1340
      throws ExecutionException, CoordinatorException, TransactionException { // 1341
    Scan scanAll = prepareScanAll(namespace1, TABLE_1); // 1342
    selection_SelectionGivenForPreparedWhenCoordinatorStateCommitted_ShouldBehaveCorrectly( // 1343
        scanAll, false, isolation, readOnly, commitType); // 1344
  } // 1345

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1348
  void getScanner_ScanAllGivenForPreparedWhenCoordinatorStateCommitted_ShouldBehaveCorrectly( // 1349
      Isolation isolation, boolean readOnly, CommitType commitType) // 1350
      throws ExecutionException, CoordinatorException, TransactionException { // 1351
    Scan scanAll = prepareScanAll(namespace1, TABLE_1); // 1352
    selection_SelectionGivenForPreparedWhenCoordinatorStateCommitted_ShouldBehaveCorrectly( // 1353
        scanAll, true, isolation, readOnly, commitType); // 1354
  } // 1355

  private void selection_SelectionGivenForPreparedWhenCoordinatorStateAborted_ShouldBehaveCorrectly( // 1357
      Selection s, boolean useScanner, Isolation isolation, boolean readOnly, CommitType commitType) // 1358
      throws ExecutionException, CoordinatorException, TransactionException { // 1359
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 1361
    long current = System.currentTimeMillis(); // 1362
    populatePreparedRecordAndCoordinatorStateRecord( // 1363
        storage, // 1364
        namespace1, // 1365
        TABLE_1, // 1366
        TransactionState.PREPARED, // 1367
        current, // 1368
        TransactionState.ABORTED, // 1369
        commitType); // 1370
    DistributedTransaction transaction = begin(manager, readOnly); // 1371

    // Act
    TransactionResult result; // 1374
    if (s instanceof Get) { // 1375
      Optional<Result> r = transaction.get((Get) s); // 1376
      assertThat(r).isPresent(); // 1377
      result = (TransactionResult) ((FilteredResult) r.get()).getOriginalResult(); // 1378
    } else { // 1379
      List<Result> results; // 1380
      if (!useScanner) { // 1381
        results = transaction.scan((Scan) s); // 1382
      } else { // 1383
        try (TransactionCrudOperable.Scanner scanner = transaction.getScanner((Scan) s)) { // 1384
          results = scanner.all(); // 1385
        } // 1386
      } // 1387
      assertThat(results.size()).isEqualTo(1); // 1388
      result = (TransactionResult) ((FilteredResult) results.get(0)).getOriginalResult(); // 1389
    } // 1390

    transaction.commit(); // 1392

    waitForRecoveryCompletion(transaction); // 1394

    // Assert

    // In all isolations, the rolled back record should be returned
    assertThat(result.getId()).isEqualTo(ANY_ID_1); // 1399
    assertThat(result.getState()).isEqualTo(TransactionState.COMMITTED); // 1400
    assertThat(result.getVersion()).isEqualTo(1); // 1401
    assertThat(result.getCommittedAt()).isEqualTo(1); // 1402

    if (isolation == Isolation.READ_COMMITTED && readOnly) { // 1404
      // In READ_COMMITTED isolation and read-only mode, recovery should not occur
      verify(recovery, never()).recover(any(Selection.class), any(TransactionResult.class), any()); // 1406
      verify(recovery, never()).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 1407
    } else { // 1408
      // In other cases, recovery should occur
      verify(recovery).recover(any(Selection.class), any(TransactionResult.class), any()); // 1410
      verify(recovery).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 1411
    } // 1412
  } // 1413

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1416
  void get_GetGivenForPreparedWhenCoordinatorStateAborted_ShouldBehaveCorrectly( // 1417
      Isolation isolation, boolean readOnly, CommitType commitType) // 1418
      throws TransactionException, ExecutionException, CoordinatorException { // 1419
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 1420
    selection_SelectionGivenForPreparedWhenCoordinatorStateAborted_ShouldBehaveCorrectly( // 1421
        get, false, isolation, readOnly, commitType); // 1422
  } // 1423

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1426
  void scan_ScanGivenForPreparedWhenCoordinatorStateAborted_ShouldBehaveCorrectly( // 1427
      Isolation isolation, boolean readOnly, CommitType commitType) // 1428
      throws TransactionException, ExecutionException, CoordinatorException { // 1429
    Scan scan = prepareScan(0, 0, 0, namespace1, TABLE_1); // 1430
    selection_SelectionGivenForPreparedWhenCoordinatorStateAborted_ShouldBehaveCorrectly( // 1431
        scan, false, isolation, readOnly, commitType); // 1432
  } // 1433

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1436
  void getScanner_ScanGivenForPreparedWhenCoordinatorStateAborted_ShouldBehaveCorrectly( // 1437
      Isolation isolation, boolean readOnly, CommitType commitType) // 1438
      throws TransactionException, ExecutionException, CoordinatorException { // 1439
    Scan scan = prepareScan(0, 0, 0, namespace1, TABLE_1); // 1440
    selection_SelectionGivenForPreparedWhenCoordinatorStateAborted_ShouldBehaveCorrectly( // 1441
        scan, true, isolation, readOnly, commitType); // 1442
  } // 1443

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1446
  void scanAll_ScanAllGivenForPreparedWhenCoordinatorStateAborted_ShouldBehaveCorrectly( // 1447
      Isolation isolation, boolean readOnly, CommitType commitType) // 1448
      throws TransactionException, ExecutionException, CoordinatorException { // 1449
    Scan scanAll = prepareScanAll(namespace1, TABLE_1); // 1450
    selection_SelectionGivenForPreparedWhenCoordinatorStateAborted_ShouldBehaveCorrectly( // 1451
        scanAll, false, isolation, readOnly, commitType); // 1452
  } // 1453

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1456
  void getScanner_ScanAllGivenForPreparedWhenCoordinatorStateAborted_ShouldBehaveCorrectly( // 1457
      Isolation isolation, boolean readOnly, CommitType commitType) // 1458
      throws TransactionException, ExecutionException, CoordinatorException { // 1459
    Scan scanAll = prepareScanAll(namespace1, TABLE_1); // 1460
    selection_SelectionGivenForPreparedWhenCoordinatorStateAborted_ShouldBehaveCorrectly( // 1461
        scanAll, true, isolation, readOnly, commitType); // 1462
  } // 1463

  private void // 1465
      selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldBehaveCorrectly( // 1466
          Selection s, // 1467
          boolean useScanner, // 1468
          Isolation isolation, // 1469
          boolean readOnly, // 1470
          CommitType commitType) // 1471
          throws ExecutionException, CoordinatorException, TransactionException { // 1472
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 1474
    long prepared_at = System.currentTimeMillis(); // 1475
    populatePreparedRecordAndCoordinatorStateRecord( // 1476
        storage, namespace1, TABLE_1, TransactionState.PREPARED, prepared_at, null, commitType); // 1477
    DistributedTransaction transaction = begin(manager, readOnly); // 1478

    // Act Assert
    if (isolation == Isolation.READ_COMMITTED) { // 1481
      // In READ_COMMITTED isolation

      // UncommittedRecordException should not be thrown
      assertThatCode( // 1485
              () -> { // 1486
                TransactionResult result; // 1487
                if (s instanceof Get) { // 1488
                  Optional<Result> r = transaction.get((Get) s); // 1489
                  assertThat(r).isPresent(); // 1490
                  result = (TransactionResult) ((FilteredResult) r.get()).getOriginalResult(); // 1491
                } else { // 1492
                  List<Result> results; // 1493
                  if (!useScanner) { // 1494
                    results = transaction.scan((Scan) s); // 1495
                  } else { // 1496
                    try (TransactionCrudOperable.Scanner scanner = // 1497
                        transaction.getScanner((Scan) s)) { // 1498
                      results = scanner.all(); // 1499
                    } // 1500
                  } // 1501
                  assertThat(results.size()).isEqualTo(1); // 1502
                  result = // 1503
                      (TransactionResult) ((FilteredResult) results.get(0)).getOriginalResult(); // 1504
                } // 1505

                // The rolled back record should be returned
                assertThat(result.getId()).isEqualTo(ANY_ID_1); // 1508
                assertThat(result.getState()).isEqualTo(TransactionState.COMMITTED); // 1509
                assertThat(result.getVersion()).isEqualTo(1); // 1510
                assertThat(result.getCommittedAt()).isEqualTo(1); // 1511
              }) // 1512
          .doesNotThrowAnyException(); // 1513

      transaction.commit(); // 1515
    } else { // 1516
      // In SNAPSHOT or SERIALIZABLE isolation

      // UncommittedRecordException should be thrown
      assertThatThrownBy( // 1520
              () -> { // 1521
                if (s instanceof Get) { // 1522
                  transaction.get((Get) s); // 1523
                } else { // 1524
                  if (!useScanner) { // 1525
                    transaction.scan((Scan) s); // 1526
                  } else { // 1527
                    try (TransactionCrudOperable.Scanner scanner = // 1528
                        transaction.getScanner((Scan) s)) { // 1529
                      scanner.all(); // 1530
                    } // 1531
                  } // 1532
                } // 1533
              }) // 1534
          .isInstanceOf(UncommittedRecordException.class); // 1535

      transaction.rollback(); // 1537
    } // 1538

    // In all cases, recovery should not occur
    verify(recovery, never()).recover(any(Selection.class), any(TransactionResult.class), any()); // 1541
    verify(coordinator, never()).putState(any(Coordinator.State.class)); // 1542
    verify(recovery, never()).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 1543
  } // 1544

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1547
  void get_GetGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldBehaveCorrectly( // 1548
      Isolation isolation, boolean readOnly, CommitType commitType) // 1549
      throws ExecutionException, CoordinatorException, TransactionException { // 1550
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 1551
    selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldBehaveCorrectly( // 1552
        get, false, isolation, readOnly, commitType); // 1553
  } // 1554

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1557
  void scan_ScanGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldBehaveCorrectly( // 1558
      Isolation isolation, boolean readOnly, CommitType commitType) // 1559
      throws ExecutionException, CoordinatorException, TransactionException { // 1560
    Scan scan = prepareScan(0, 0, 0, namespace1, TABLE_1); // 1561
    selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldBehaveCorrectly( // 1562
        scan, false, isolation, readOnly, commitType); // 1563
  } // 1564

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1567
  void // 1568
      getScanner_ScanGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldBehaveCorrectly( // 1569
          Isolation isolation, boolean readOnly, CommitType commitType) // 1570
          throws ExecutionException, CoordinatorException, TransactionException { // 1571
    Scan scan = prepareScan(0, 0, 0, namespace1, TABLE_1); // 1572
    selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldBehaveCorrectly( // 1573
        scan, true, isolation, readOnly, commitType); // 1574
  } // 1575

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1578
  void // 1579
      scanAll_ScanAllGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldBehaveCorrectly( // 1580
          Isolation isolation, boolean readOnly, CommitType commitType) // 1581
          throws ExecutionException, CoordinatorException, TransactionException { // 1582
    Scan scanAll = prepareScanAll(namespace1, TABLE_1); // 1583
    selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldBehaveCorrectly( // 1584
        scanAll, false, isolation, readOnly, commitType); // 1585
  } // 1586

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1589
  void // 1590
      getScanner_ScanAllGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldBehaveCorrectly( // 1591
          Isolation isolation, boolean readOnly, CommitType commitType) // 1592
          throws ExecutionException, CoordinatorException, TransactionException { // 1593
    Scan scanAll = prepareScanAll(namespace1, TABLE_1); // 1594
    selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldBehaveCorrectly( // 1595
        scanAll, true, isolation, readOnly, commitType); // 1596
  } // 1597

  private void // 1599
      selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldBehaveCorrectly( // 1600
          Selection s, // 1601
          boolean useScanner, // 1602
          Isolation isolation, // 1603
          boolean readOnly, // 1604
          CommitType commitType) // 1605
          throws ExecutionException, CoordinatorException, TransactionException { // 1606
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 1608
    long prepared_at = System.currentTimeMillis() - RecoveryHandler.TRANSACTION_LIFETIME_MILLIS - 1; // 1609
    String ongoingTxId = // 1610
        populatePreparedRecordAndCoordinatorStateRecord( // 1611
            storage, namespace1, TABLE_1, TransactionState.PREPARED, prepared_at, null, commitType); // 1612
    DistributedTransaction transaction = begin(manager, readOnly); // 1613

    // Act
    TransactionResult result; // 1616
    if (s instanceof Get) { // 1617
      Optional<Result> r = transaction.get((Get) s); // 1618
      assertThat(r).isPresent(); // 1619
      result = (TransactionResult) ((FilteredResult) r.get()).getOriginalResult(); // 1620
    } else { // 1621
      List<Result> results; // 1622
      if (!useScanner) { // 1623
        results = transaction.scan((Scan) s); // 1624
      } else { // 1625
        try (TransactionCrudOperable.Scanner scanner = transaction.getScanner((Scan) s)) { // 1626
          results = scanner.all(); // 1627
        } // 1628
      } // 1629
      assertThat(results.size()).isEqualTo(1); // 1630
      result = (TransactionResult) ((FilteredResult) results.get(0)).getOriginalResult(); // 1631
    } // 1632

    transaction.commit(); // 1634

    waitForRecoveryCompletion(transaction); // 1636

    // Assert

    // In all isolations, the rolled back record should be returned
    assertThat(result.getId()).isEqualTo(ANY_ID_1); // 1641
    assertThat(result.getState()).isEqualTo(TransactionState.COMMITTED); // 1642
    assertThat(result.getVersion()).isEqualTo(1); // 1643
    assertThat(result.getCommittedAt()).isEqualTo(1); // 1644

    if (isolation == Isolation.READ_COMMITTED && readOnly) { // 1646
      // In READ_COMMITTED isolation and read-only mode, recovery should not occur
      verify(recovery, never()).recover(any(Selection.class), any(TransactionResult.class), any()); // 1648
      verify(coordinator, never()).putState(any(Coordinator.State.class)); // 1649
      verify(recovery, never()).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 1650
    } else { // 1651
      // In other cases, recovery should occur

      verify(recovery).recover(any(Selection.class), any(TransactionResult.class), any()); // 1654
      verify(coordinator).putState(new Coordinator.State(ongoingTxId, TransactionState.ABORTED)); // 1655
      verify(recovery).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 1656
    } // 1657
  } // 1658

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1661
  void get_GetGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldBehaveCorrectly( // 1662
      Isolation isolation, boolean readOnly, CommitType commitType) // 1663
      throws ExecutionException, CoordinatorException, TransactionException { // 1664
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 1665
    selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldBehaveCorrectly( // 1666
        get, false, isolation, readOnly, commitType); // 1667
  } // 1668

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1671
  void scan_ScanGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldBehaveCorrectly( // 1672
      Isolation isolation, boolean readOnly, CommitType commitType) // 1673
      throws ExecutionException, CoordinatorException, TransactionException { // 1674
    Scan scan = prepareScan(0, 0, 0, namespace1, TABLE_1); // 1675
    selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldBehaveCorrectly( // 1676
        scan, false, isolation, readOnly, commitType); // 1677
  } // 1678

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1681
  void getScanner_ScanGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldBehaveCorrectly( // 1682
      Isolation isolation, boolean readOnly, CommitType commitType) // 1683
      throws ExecutionException, CoordinatorException, TransactionException { // 1684
    Scan scan = prepareScan(0, 0, 0, namespace1, TABLE_1); // 1685
    selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldBehaveCorrectly( // 1686
        scan, true, isolation, readOnly, commitType); // 1687
  } // 1688

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1691
  void // 1692
      getScanner_ScanAllGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldBehaveCorrectly( // 1693
          Isolation isolation, boolean readOnly, CommitType commitType) // 1694
          throws ExecutionException, CoordinatorException, TransactionException { // 1695
    Scan scanAll = prepareScanAll(namespace1, TABLE_1); // 1696
    selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldBehaveCorrectly( // 1697
        scanAll, true, isolation, readOnly, commitType); // 1698
  } // 1699

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1702
  void scanAll_ScanAllGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldBehaveCorrectly( // 1703
      Isolation isolation, boolean readOnly, CommitType commitType) // 1704
      throws ExecutionException, CoordinatorException, TransactionException { // 1705
    Scan scanAll = prepareScanAll(namespace1, TABLE_1); // 1706
    selection_SelectionGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldBehaveCorrectly( // 1707
        scanAll, false, isolation, readOnly, commitType); // 1708
  } // 1709

  private void // 1711
      selection_SelectionGivenForDeletedWhenCoordinatorStateCommitted_ShouldBehaveCorrectly( // 1712
          Selection s, // 1713
          boolean useScanner, // 1714
          Isolation isolation, // 1715
          boolean readOnly, // 1716
          CommitType commitType) // 1717
          throws ExecutionException, CoordinatorException, TransactionException { // 1718
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 1720
    long current = System.currentTimeMillis(); // 1721
    populatePreparedRecordAndCoordinatorStateRecord( // 1722
        storage, // 1723
        namespace1, // 1724
        TABLE_1, // 1725
        TransactionState.DELETED, // 1726
        current, // 1727
        TransactionState.COMMITTED, // 1728
        commitType); // 1729
    DistributedTransaction transaction = begin(manager, readOnly); // 1730

    // Act
    @Nullable TransactionResult result; // 1733
    if (s instanceof Get) { // 1734
      Optional<Result> r = transaction.get((Get) s); // 1735
      result = // 1736
          r.map(value -> (TransactionResult) ((FilteredResult) value).getOriginalResult()) // 1737
              .orElse(null); // 1738
    } else { // 1739
      List<Result> results; // 1740
      if (!useScanner) { // 1741
        results = transaction.scan((Scan) s); // 1742
      } else { // 1743
        try (TransactionCrudOperable.Scanner scanner = transaction.getScanner((Scan) s)) { // 1744
          results = scanner.all(); // 1745
        } // 1746
      } // 1747

      if (!results.isEmpty()) { // 1749
        assertThat(results.size()).isEqualTo(1); // 1750
        result = (TransactionResult) ((FilteredResult) results.get(0)).getOriginalResult(); // 1751
      } else { // 1752
        result = null; // 1753
      } // 1754
    } // 1755

    transaction.commit(); // 1757

    waitForRecoveryCompletion(transaction); // 1759

    // Assert
    if (isolation == Isolation.READ_COMMITTED) { // 1762
      // In READ_COMMITTED isolation

      // The rolled back record should be returned
      assertThat(result).isNotNull(); // 1766
      assertThat(result.getId()).isEqualTo(ANY_ID_1); // 1767
      assertThat(result.getState()).isEqualTo(TransactionState.COMMITTED); // 1768
      assertThat(result.getVersion()).isEqualTo(1); // 1769
      assertThat(result.getCommittedAt()).isEqualTo(1); // 1770

      if (readOnly) { // 1772
        // In read-only mode, recovery should not occur
        verify(recovery, never()) // 1774
            .recover(any(Selection.class), any(TransactionResult.class), any()); // 1775
        verify(recovery, never()) // 1776
            .rollforwardRecord(any(Selection.class), any(TransactionResult.class)); // 1777
      } else { // 1778
        // In read-write mode, recovery should occur
        verify(recovery).recover(any(Selection.class), any(TransactionResult.class), any()); // 1780
        verify(recovery).rollforwardRecord(any(Selection.class), any(TransactionResult.class)); // 1781
      } // 1782
    } else { // 1783
      // In SNAPSHOT or SERIALIZABLE isolation

      // The rolled forward record should be returned
      assertThat(result).isNull(); // 1787

      // Recovery should occur
      verify(recovery).recover(any(Selection.class), any(TransactionResult.class), any()); // 1790
      verify(recovery).rollforwardRecord(any(Selection.class), any(TransactionResult.class)); // 1791
    } // 1792
  } // 1793

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1796
  void get_GetGivenForDeletedWhenCoordinatorStateCommitted_ShouldBehaveCorrectly( // 1797
      Isolation isolation, boolean readOnly, CommitType commitType) // 1798
      throws ExecutionException, CoordinatorException, TransactionException { // 1799
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 1800
    selection_SelectionGivenForDeletedWhenCoordinatorStateCommitted_ShouldBehaveCorrectly( // 1801
        get, false, isolation, readOnly, commitType); // 1802
  } // 1803

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1806
  void scan_ScanGivenForDeletedWhenCoordinatorStateCommitted_ShouldBehaveCorrectly( // 1807
      Isolation isolation, boolean readOnly, CommitType commitType) // 1808
      throws ExecutionException, CoordinatorException, TransactionException { // 1809
    Scan scan = prepareScan(0, 0, 0, namespace1, TABLE_1); // 1810
    selection_SelectionGivenForDeletedWhenCoordinatorStateCommitted_ShouldBehaveCorrectly( // 1811
        scan, false, isolation, readOnly, commitType); // 1812
  } // 1813

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1816
  void getScanner_ScanGivenForDeletedWhenCoordinatorStateCommitted_ShouldBehaveCorrectly( // 1817
      Isolation isolation, boolean readOnly, CommitType commitType) // 1818
      throws ExecutionException, CoordinatorException, TransactionException { // 1819
    Scan scan = prepareScan(0, 0, 0, namespace1, TABLE_1); // 1820
    selection_SelectionGivenForDeletedWhenCoordinatorStateCommitted_ShouldBehaveCorrectly( // 1821
        scan, true, isolation, readOnly, commitType); // 1822
  } // 1823

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1826
  void scanAll_ScanAllGivenForDeletedWhenCoordinatorStateCommitted_ShouldBehaveCorrectly( // 1827
      Isolation isolation, boolean readOnly, CommitType commitType) // 1828
      throws ExecutionException, CoordinatorException, TransactionException { // 1829
    Scan scanAll = prepareScanAll(namespace1, TABLE_1); // 1830
    selection_SelectionGivenForDeletedWhenCoordinatorStateCommitted_ShouldBehaveCorrectly( // 1831
        scanAll, false, isolation, readOnly, commitType); // 1832
  } // 1833

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1836
  void getScanner_ScanAllGivenForDeletedWhenCoordinatorStateCommitted_ShouldBehaveCorrectly( // 1837
      Isolation isolation, boolean readOnly, CommitType commitType) // 1838
      throws ExecutionException, CoordinatorException, TransactionException { // 1839
    Scan scanAll = prepareScanAll(namespace1, TABLE_1); // 1840
    selection_SelectionGivenForDeletedWhenCoordinatorStateCommitted_ShouldBehaveCorrectly( // 1841
        scanAll, true, isolation, readOnly, commitType); // 1842
  } // 1843

  private void selection_SelectionGivenForDeletedWhenCoordinatorStateAborted_ShouldBehaveCorrectly( // 1845
      Selection s, boolean useScanner, Isolation isolation, boolean readOnly, CommitType commitType) // 1846
      throws ExecutionException, CoordinatorException, TransactionException { // 1847
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 1849
    long current = System.currentTimeMillis(); // 1850
    populatePreparedRecordAndCoordinatorStateRecord( // 1851
        storage, // 1852
        namespace1, // 1853
        TABLE_1, // 1854
        TransactionState.DELETED, // 1855
        current, // 1856
        TransactionState.ABORTED, // 1857
        commitType); // 1858
    DistributedTransaction transaction = begin(manager, readOnly); // 1859

    // Act
    TransactionResult result; // 1862
    if (s instanceof Get) { // 1863
      Optional<Result> r = transaction.get((Get) s); // 1864
      assertThat(r).isPresent(); // 1865
      result = (TransactionResult) ((FilteredResult) r.get()).getOriginalResult(); // 1866
    } else { // 1867
      List<Result> results; // 1868
      if (!useScanner) { // 1869
        results = transaction.scan((Scan) s); // 1870
      } else { // 1871
        try (TransactionCrudOperable.Scanner scanner = transaction.getScanner((Scan) s)) { // 1872
          results = scanner.all(); // 1873
        } // 1874
      } // 1875
      assertThat(results.size()).isEqualTo(1); // 1876
      result = (TransactionResult) ((FilteredResult) results.get(0)).getOriginalResult(); // 1877
    } // 1878

    transaction.commit(); // 1880

    waitForRecoveryCompletion(transaction); // 1882

    // Assert

    // In all isolations, the rolled back record should be returned
    assertThat(result.getId()).isEqualTo(ANY_ID_1); // 1887
    assertThat(result.getState()).isEqualTo(TransactionState.COMMITTED); // 1888
    assertThat(result.getVersion()).isEqualTo(1); // 1889
    assertThat(result.getCommittedAt()).isEqualTo(1); // 1890

    if (isolation == Isolation.READ_COMMITTED && readOnly) { // 1892
      // In READ_COMMITTED isolation and read-only mode, recovery should not occur
      verify(recovery, never()).recover(any(Selection.class), any(TransactionResult.class), any()); // 1894
      verify(recovery, never()).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 1895
    } else { // 1896
      // In other cases, recovery should occur
      verify(recovery).recover(any(Selection.class), any(TransactionResult.class), any()); // 1898
      verify(recovery).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 1899
    } // 1900
  } // 1901

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1904
  void get_GetGivenForDeletedWhenCoordinatorStateAborted_ShouldBehaveCorrectly( // 1905
      Isolation isolation, boolean readOnly, CommitType commitType) // 1906
      throws ExecutionException, CoordinatorException, TransactionException { // 1907
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 1908
    selection_SelectionGivenForDeletedWhenCoordinatorStateAborted_ShouldBehaveCorrectly( // 1909
        get, false, isolation, readOnly, commitType); // 1910
  } // 1911

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1914
  void scan_ScanGivenForDeletedWhenCoordinatorStateAborted_ShouldBehaveCorrectly( // 1915
      Isolation isolation, boolean readOnly, CommitType commitType) // 1916
      throws ExecutionException, CoordinatorException, TransactionException { // 1917
    Scan scan = prepareScan(0, 0, 0, namespace1, TABLE_1); // 1918
    selection_SelectionGivenForDeletedWhenCoordinatorStateAborted_ShouldBehaveCorrectly( // 1919
        scan, false, isolation, readOnly, commitType); // 1920
  } // 1921

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1924
  void getScanner_ScanGivenForDeletedWhenCoordinatorStateAborted_ShouldBehaveCorrectly( // 1925
      Isolation isolation, boolean readOnly, CommitType commitType) // 1926
      throws ExecutionException, CoordinatorException, TransactionException { // 1927
    Scan scan = prepareScan(0, 0, 0, namespace1, TABLE_1); // 1928
    selection_SelectionGivenForDeletedWhenCoordinatorStateAborted_ShouldBehaveCorrectly( // 1929
        scan, true, isolation, readOnly, commitType); // 1930
  } // 1931

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1934
  void scanAll_ScanAllGivenForDeletedWhenCoordinatorStateAborted_ShouldBehaveCorrectly( // 1935
      Isolation isolation, boolean readOnly, CommitType commitType) // 1936
      throws ExecutionException, CoordinatorException, TransactionException { // 1937
    Scan scanAll = prepareScanAll(namespace1, TABLE_1); // 1938
    selection_SelectionGivenForDeletedWhenCoordinatorStateAborted_ShouldBehaveCorrectly( // 1939
        scanAll, false, isolation, readOnly, commitType); // 1940
  } // 1941

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 1944
  void getScanner_ScanAllGivenForDeletedWhenCoordinatorStateAborted_ShouldBehaveCorrectly( // 1945
      Isolation isolation, boolean readOnly, CommitType commitType) // 1946
      throws ExecutionException, CoordinatorException, TransactionException { // 1947
    Scan scanAll = prepareScanAll(namespace1, TABLE_1); // 1948
    selection_SelectionGivenForDeletedWhenCoordinatorStateAborted_ShouldBehaveCorrectly( // 1949
        scanAll, true, isolation, readOnly, commitType); // 1950
  } // 1951

  private void // 1953
      selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldBehaveCorrectly( // 1954
          Selection s, // 1955
          boolean useScanner, // 1956
          Isolation isolation, // 1957
          boolean readOnly, // 1958
          CommitType commitType) // 1959
          throws ExecutionException, CoordinatorException, TransactionException { // 1960
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 1962
    long prepared_at = System.currentTimeMillis(); // 1963
    populatePreparedRecordAndCoordinatorStateRecord( // 1964
        storage, namespace1, TABLE_1, TransactionState.DELETED, prepared_at, null, commitType); // 1965
    DistributedTransaction transaction = begin(manager, readOnly); // 1966

    // Act Assert
    if (isolation == Isolation.READ_COMMITTED) { // 1969
      // In READ_COMMITTED isolation

      // UncommittedRecordException should not be thrown
      assertThatCode( // 1973
              () -> { // 1974
                TransactionResult result; // 1975
                if (s instanceof Get) { // 1976
                  Optional<Result> r = transaction.get((Get) s); // 1977
                  assertThat(r).isPresent(); // 1978
                  result = (TransactionResult) ((FilteredResult) r.get()).getOriginalResult(); // 1979
                } else { // 1980
                  List<Result> results; // 1981
                  if (!useScanner) { // 1982
                    results = transaction.scan((Scan) s); // 1983
                  } else { // 1984
                    try (TransactionCrudOperable.Scanner scanner = // 1985
                        transaction.getScanner((Scan) s)) { // 1986
                      results = scanner.all(); // 1987
                    } // 1988
                  } // 1989
                  assertThat(results.size()).isEqualTo(1); // 1990
                  result = // 1991
                      (TransactionResult) ((FilteredResult) results.get(0)).getOriginalResult(); // 1992
                } // 1993

                // The rolled back record should be returned
                assertThat(result.getId()).isEqualTo(ANY_ID_1); // 1996
                assertThat(result.getState()).isEqualTo(TransactionState.COMMITTED); // 1997
                assertThat(result.getVersion()).isEqualTo(1); // 1998
                assertThat(result.getCommittedAt()).isEqualTo(1); // 1999
              }) // 2000
          .doesNotThrowAnyException(); // 2001

      transaction.commit(); // 2003
    } else { // 2004
      // In SNAPSHOT or SERIALIZABLE isolation

      // UncommittedRecordException should be thrown
      assertThatThrownBy( // 2008
              () -> { // 2009
                if (s instanceof Get) { // 2010
                  transaction.get((Get) s); // 2011
                } else { // 2012
                  if (!useScanner) { // 2013
                    transaction.scan((Scan) s); // 2014
                  } else { // 2015
                    try (TransactionCrudOperable.Scanner scanner = // 2016
                        transaction.getScanner((Scan) s)) { // 2017
                      scanner.all(); // 2018
                    } // 2019
                  } // 2020
                } // 2021
              }) // 2022
          .isInstanceOf(UncommittedRecordException.class); // 2023

      transaction.rollback(); // 2025
    } // 2026

    // In all cases, recovery should not occur
    verify(recovery, never()).recover(any(Selection.class), any(TransactionResult.class), any()); // 2029
    verify(coordinator, never()).putState(any(Coordinator.State.class)); // 2030
    verify(recovery, never()).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 2031
  } // 2032

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 2035
  void get_GetGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldBehaveCorrectly( // 2036
      Isolation isolation, boolean readOnly, CommitType commitType) // 2037
      throws ExecutionException, CoordinatorException, TransactionException { // 2038
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 2039
    selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldBehaveCorrectly( // 2040
        get, false, isolation, readOnly, commitType); // 2041
  } // 2042

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 2045
  void scan_ScanGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldBehaveCorrectly( // 2046
      Isolation isolation, boolean readOnly, CommitType commitType) // 2047
      throws ExecutionException, CoordinatorException, TransactionException { // 2048
    Scan scan = prepareScan(0, 0, 0, namespace1, TABLE_1); // 2049
    selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldBehaveCorrectly( // 2050
        scan, false, isolation, readOnly, commitType); // 2051
  } // 2052

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 2055
  void // 2056
      getScanner_ScanGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldBehaveCorrectly( // 2057
          Isolation isolation, boolean readOnly, CommitType commitType) // 2058
          throws ExecutionException, CoordinatorException, TransactionException { // 2059
    Scan scan = prepareScan(0, 0, 0, namespace1, TABLE_1); // 2060
    selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldBehaveCorrectly( // 2061
        scan, true, isolation, readOnly, commitType); // 2062
  } // 2063

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 2066
  void // 2067
      scanAll_ScanAllGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldBehaveCorrectly( // 2068
          Isolation isolation, boolean readOnly, CommitType commitType) // 2069
          throws ExecutionException, CoordinatorException, TransactionException { // 2070
    Scan scanAll = prepareScanAll(namespace1, TABLE_1); // 2071
    selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldBehaveCorrectly( // 2072
        scanAll, false, isolation, readOnly, commitType); // 2073
  } // 2074

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 2077
  void // 2078
      getScanner_ScanAllGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldBehaveCorrectly( // 2079
          Isolation isolation, boolean readOnly, CommitType commitType) // 2080
          throws ExecutionException, CoordinatorException, TransactionException { // 2081
    Scan scanAll = prepareScanAll(namespace1, TABLE_1); // 2082
    selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldBehaveCorrectly( // 2083
        scanAll, true, isolation, readOnly, commitType); // 2084
  } // 2085

  private void // 2087
      selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldBehaveCorrectly( // 2088
          Selection s, // 2089
          boolean useScanner, // 2090
          Isolation isolation, // 2091
          boolean readOnly, // 2092
          CommitType commitType) // 2093
          throws ExecutionException, CoordinatorException, TransactionException { // 2094
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 2096
    long prepared_at = System.currentTimeMillis() - RecoveryHandler.TRANSACTION_LIFETIME_MILLIS - 1; // 2097
    String ongoingTxId = // 2098
        populatePreparedRecordAndCoordinatorStateRecord( // 2099
            storage, namespace1, TABLE_1, TransactionState.DELETED, prepared_at, null, commitType); // 2100
    DistributedTransaction transaction = begin(manager, readOnly); // 2101

    // Act
    TransactionResult result; // 2104
    if (s instanceof Get) { // 2105
      Optional<Result> r = transaction.get((Get) s); // 2106
      assertThat(r).isPresent(); // 2107
      result = (TransactionResult) ((FilteredResult) r.get()).getOriginalResult(); // 2108
    } else { // 2109
      List<Result> results; // 2110
      if (!useScanner) { // 2111
        results = transaction.scan((Scan) s); // 2112
      } else { // 2113
        try (TransactionCrudOperable.Scanner scanner = transaction.getScanner((Scan) s)) { // 2114
          results = scanner.all(); // 2115
        } // 2116
      } // 2117
      assertThat(results.size()).isEqualTo(1); // 2118
      result = (TransactionResult) ((FilteredResult) results.get(0)).getOriginalResult(); // 2119
    } // 2120

    transaction.commit(); // 2122

    // Wait for the recovery to complete
    waitForRecoveryCompletion(transaction); // 2125

    // Assert

    // In all isolations, the rolled back record should be returned
    assertThat(result.getId()).isEqualTo(ANY_ID_1); // 2130
    assertThat(result.getState()).isEqualTo(TransactionState.COMMITTED); // 2131
    assertThat(result.getVersion()).isEqualTo(1); // 2132
    assertThat(result.getCommittedAt()).isEqualTo(1); // 2133

    if (isolation == Isolation.READ_COMMITTED && readOnly) { // 2135
      // In READ_COMMITTED isolation and read-only mode, recovery should not occur
      verify(recovery, never()).recover(any(Selection.class), any(TransactionResult.class), any()); // 2137
      verify(recovery, never()).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 2138
    } else { // 2139
      // In other cases, recovery should occur
      verify(recovery).recover(any(Selection.class), any(TransactionResult.class), any()); // 2141
      verify(coordinator).putState(new Coordinator.State(ongoingTxId, TransactionState.ABORTED)); // 2142
      verify(recovery).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 2143
    } // 2144
  } // 2145

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 2148
  void get_GetGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldBehaveCorrectly( // 2149
      Isolation isolation, boolean readOnly, CommitType commitType) // 2150
      throws ExecutionException, CoordinatorException, TransactionException { // 2151
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 2152
    selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldBehaveCorrectly( // 2153
        get, false, isolation, readOnly, commitType); // 2154
  } // 2155

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 2158
  void scan_ScanGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldBehaveCorrectly( // 2159
      Isolation isolation, boolean readOnly, CommitType commitType) // 2160
      throws ExecutionException, CoordinatorException, TransactionException { // 2161
    Scan scan = prepareScan(0, 0, 0, namespace1, TABLE_1); // 2162
    selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldBehaveCorrectly( // 2163
        scan, false, isolation, readOnly, commitType); // 2164
  } // 2165

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 2168
  void getScanner_ScanGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldBehaveCorrectly( // 2169
      Isolation isolation, boolean readOnly, CommitType commitType) // 2170
      throws ExecutionException, CoordinatorException, TransactionException { // 2171
    Scan scan = prepareScan(0, 0, 0, namespace1, TABLE_1); // 2172
    selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldBehaveCorrectly( // 2173
        scan, true, isolation, readOnly, commitType); // 2174
  } // 2175

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 2178
  void scanAll_ScanAllGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldBehaveCorrectly( // 2179
      Isolation isolation, boolean readOnly, CommitType commitType) // 2180
      throws ExecutionException, CoordinatorException, TransactionException { // 2181
    Scan scanAll = prepareScanAll(namespace1, TABLE_1); // 2182
    selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldBehaveCorrectly( // 2183
        scanAll, false, isolation, readOnly, commitType); // 2184
  } // 2185

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyModeAndCommitType") // 2188
  void // 2189
      getScanner_ScanAllGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldBehaveCorrectly( // 2190
          Isolation isolation, boolean readOnly, CommitType commitType) // 2191
          throws ExecutionException, CoordinatorException, TransactionException { // 2192
    Scan scanAll = prepareScanAll(namespace1, TABLE_1); // 2193
    selection_SelectionGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldBehaveCorrectly( // 2194
        scanAll, true, isolation, readOnly, commitType); // 2195
  } // 2196

  @ParameterizedTest
  @MethodSource("isolationAndCommitType") // 2199
  void update_UpdateGivenForPreparedWhenCoordinatorStateCommitted_ShouldBehaveCorrectly( // 2200
      Isolation isolation, CommitType commitType) // 2201
      throws ExecutionException, CoordinatorException, TransactionException { // 2202
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 2204
    long current = System.currentTimeMillis(); // 2205
    populatePreparedRecordAndCoordinatorStateRecord( // 2206
        storage, // 2207
        namespace1, // 2208
        TABLE_1, // 2209
        TransactionState.PREPARED, // 2210
        current, // 2211
        TransactionState.COMMITTED, // 2212
        commitType); // 2213

    Get get = // 2215
        Get.newBuilder() // 2216
            .namespace(namespace1) // 2217
            .table(TABLE_1) // 2218
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 2219
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 2220
            .build(); // 2221

    DistributedTransaction transaction = manager.begin(); // 2223

    // Act Assert
    Optional<Result> result = transaction.get(get); // 2226
    assertThat(result.isPresent()).isTrue(); // 2227

    if (isolation == Isolation.READ_COMMITTED) { // 2229
      // In READ_COMMITTED isolation

      // The rolled back record should be returned
      assertThat(result.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 2233
    } else { // 2234
      // In SNAPSHOT or SERIALIZABLE isolation

      // The rolled forward record should be returned
      assertThat(result.get().getInt(BALANCE)).isEqualTo(NEW_BALANCE); // 2238
    } // 2239

    transaction.update( // 2241
        Update.newBuilder() // 2242
            .namespace(namespace1) // 2243
            .table(TABLE_1) // 2244
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 2245
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 2246
            .intValue(BALANCE, result.get().getInt(BALANCE) + 100) // 2247
            .build()); // 2248

    if (isolation == Isolation.READ_COMMITTED) { // 2250
      assertThatThrownBy(transaction::commit).isInstanceOf(CommitConflictException.class); // 2251
      transaction.rollback(); // 2252
    } else { // 2253
      // In SNAPSHOT or SERIALIZABLE isolation
      // Should commit without any exceptions
      transaction.commit(); // 2256
    } // 2257

    Optional<Result> actual = manager.get(get); // 2259
    assertThat(actual.isPresent()).isTrue(); // 2260

    if (isolation == Isolation.READ_COMMITTED) { // 2262
      // In READ_COMMITTED isolation

      // The transaction should not have committed
      assertThat(actual.get().getInt(BALANCE)).isEqualTo(NEW_BALANCE); // 2266
    } else { // 2267
      // In SNAPSHOT or SERIALIZABLE isolation

      // The transaction should have committed
      assertThat(actual.get().getInt(BALANCE)).isEqualTo(NEW_BALANCE + 100); // 2271
    } // 2272

    // In all isolations, recovery should occur
    verify(recovery).recover(any(Selection.class), any(TransactionResult.class), any()); // 2275
    verify(recovery).rollforwardRecord(any(Selection.class), any(TransactionResult.class)); // 2276
  } // 2277

  @ParameterizedTest
  @MethodSource("isolationAndCommitType") // 2280
  void update_UpdateGivenForPreparedWhenCoordinatorStateAborted_ShouldBehaveCorrectly( // 2281
      Isolation isolation, CommitType commitType) // 2282
      throws ExecutionException, CoordinatorException, TransactionException { // 2283
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 2285
    long current = System.currentTimeMillis(); // 2286
    populatePreparedRecordAndCoordinatorStateRecord( // 2287
        storage, // 2288
        namespace1, // 2289
        TABLE_1, // 2290
        TransactionState.PREPARED, // 2291
        current, // 2292
        TransactionState.ABORTED, // 2293
        commitType); // 2294

    Get get = // 2296
        Get.newBuilder() // 2297
            .namespace(namespace1) // 2298
            .table(TABLE_1) // 2299
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 2300
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 2301
            .build(); // 2302

    DistributedTransaction transaction = manager.begin(); // 2304

    // Act Assert
    Optional<Result> result = transaction.get(get); // 2307

    // In all isolations, the rolled back record should be returned
    assertThat(result.isPresent()).isTrue(); // 2310
    assertThat(result.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 2311

    transaction.update( // 2313
        Update.newBuilder() // 2314
            .namespace(namespace1) // 2315
            .table(TABLE_1) // 2316
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 2317
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 2318
            .intValue(BALANCE, result.get().getInt(BALANCE) + 100) // 2319
            .build()); // 2320

    transaction.commit(); // 2322

    Optional<Result> actual = manager.get(get); // 2324

    // In all isolations, no anomalies occur
    assertThat(actual.isPresent()).isTrue(); // 2327
    assertThat(actual.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE + 100); // 2328

    // In all isolations, recovery should occur
    verify(recovery).recover(any(Selection.class), any(TransactionResult.class), any()); // 2331
    verify(recovery).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 2332
  } // 2333

  @ParameterizedTest
  @MethodSource("isolationAndCommitType") // 2336
  void update_UpdateGivenForPreparedWhenCoordinatorStateNotExistAndNotExpired_ShouldBehaveCorrectly( // 2337
      Isolation isolation, CommitType commitType) // 2338
      throws ExecutionException, CoordinatorException, TransactionException { // 2339
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 2341
    long prepared_at = System.currentTimeMillis(); // 2342
    populatePreparedRecordAndCoordinatorStateRecord( // 2343
        storage, namespace1, TABLE_1, TransactionState.PREPARED, prepared_at, null, commitType); // 2344

    DistributedTransaction transaction = manager.begin(); // 2346

    Update update = // 2348
        Update.newBuilder() // 2349
            .namespace(namespace1) // 2350
            .table(TABLE_1) // 2351
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 2352
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 2353
            .intValue(BALANCE, 100) // 2354
            .build(); // 2355

    // Act Assert
    if (isolation == Isolation.READ_COMMITTED) { // 2358
      // In READ_COMMITTED isolation

      // UncommittedRecordException should not be thrown when trying to update
      assertThatCode(() -> transaction.update(update)).doesNotThrowAnyException(); // 2362

      // CommitConflictException should be thrown at the commit phase
      assertThatThrownBy(transaction::commit).isInstanceOf(CommitConflictException.class); // 2365
    } else { // 2366
      // In SNAPSHOT or SERIALIZABLE isolation

      // UncommittedRecordException should be thrown when trying to update
      assertThatThrownBy(() -> transaction.update(update)) // 2370
          .isInstanceOf(UncommittedRecordException.class); // 2371

      transaction.rollback(); // 2373
    } // 2374

    // In all isolations, recovery should not occur
    verify(recovery, never()).recover(any(Selection.class), any(TransactionResult.class), any()); // 2377
    verify(recovery, never()).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 2378
    verify(coordinator, never()).putState(any(Coordinator.State.class)); // 2379
  } // 2380

  @ParameterizedTest
  @MethodSource("isolationAndCommitType") // 2383
  void update_UpdateGivenForPreparedWhenCoordinatorStateNotExistAndExpired_ShouldBehaveCorrectly( // 2384
      Isolation isolation, CommitType commitType) // 2385
      throws ExecutionException, CoordinatorException, TransactionException { // 2386
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 2388
    long prepared_at = System.currentTimeMillis() - RecoveryHandler.TRANSACTION_LIFETIME_MILLIS - 1; // 2389
    String ongoingTxId = // 2390
        populatePreparedRecordAndCoordinatorStateRecord( // 2391
            storage, namespace1, TABLE_1, TransactionState.PREPARED, prepared_at, null, commitType); // 2392

    Get get = // 2394
        Get.newBuilder() // 2395
            .namespace(namespace1) // 2396
            .table(TABLE_1) // 2397
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 2398
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 2399
            .build(); // 2400

    DistributedTransaction transaction = manager.begin(); // 2402

    // Act Assert
    Optional<Result> result = transaction.get(get); // 2405

    // In all isolations, the rolled back record should be returned
    assertThat(result.isPresent()).isTrue(); // 2408
    assertThat(result.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 2409

    transaction.update( // 2411
        Update.newBuilder() // 2412
            .namespace(namespace1) // 2413
            .table(TABLE_1) // 2414
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 2415
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 2416
            .intValue(BALANCE, result.get().getInt(BALANCE) + 100) // 2417
            .build()); // 2418

    transaction.commit(); // 2420

    Optional<Result> actual = manager.get(get); // 2422

    // In all isolations, no anomalies occur
    assertThat(actual.isPresent()).isTrue(); // 2425
    assertThat(actual.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE + 100); // 2426

    // In all isolations, recovery should occur
    verify(recovery).recover(any(Selection.class), any(TransactionResult.class), any()); // 2429
    verify(coordinator).putState(new Coordinator.State(ongoingTxId, TransactionState.ABORTED)); // 2430
    verify(recovery).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 2431
  } // 2432

  @ParameterizedTest
  @MethodSource("isolationAndCommitType") // 2435
  void insert_InsertGivenForDeletedWhenCoordinatorStateCommitted_ShouldBehaveCorrectly( // 2436
      Isolation isolation, CommitType commitType) // 2437
      throws ExecutionException, CoordinatorException, TransactionException { // 2438
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 2440
    long current = System.currentTimeMillis(); // 2441
    populatePreparedRecordAndCoordinatorStateRecord( // 2442
        storage, // 2443
        namespace1, // 2444
        TABLE_1, // 2445
        TransactionState.DELETED, // 2446
        current, // 2447
        TransactionState.COMMITTED, // 2448
        commitType); // 2449

    Get get = // 2451
        Get.newBuilder() // 2452
            .namespace(namespace1) // 2453
            .table(TABLE_1) // 2454
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 2455
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 2456
            .build(); // 2457

    DistributedTransaction transaction = manager.begin(); // 2459

    // Act Assert
    Optional<Result> result = transaction.get(get); // 2462

    if (isolation == Isolation.READ_COMMITTED) { // 2464
      // In READ_COMMITTED isolation, the rolled back record should be returned
      assertThat(result.isPresent()).isTrue(); // 2466
      assertThat(result.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 2467
    } else { // 2468
      // In SNAPSHOT or SERIALIZABLE isolation, no record should be returned
      assertThat(result.isPresent()).isFalse(); // 2470
    } // 2471

    int expectedBalance = 100; // 2473

    transaction.insert( // 2475
        Insert.newBuilder() // 2476
            .namespace(namespace1) // 2477
            .table(TABLE_1) // 2478
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 2479
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 2480
            .intValue(BALANCE, expectedBalance) // 2481
            .build()); // 2482

    transaction.commit(); // 2484

    Optional<Result> actual = manager.get(get); // 2486

    // In all isolations, the inserted record should be returned
    assertThat(actual.isPresent()).isTrue(); // 2489
    assertThat(actual.get().getInt(BALANCE)).isEqualTo(expectedBalance); // 2490

    // In all isolations, recovery should occur
    verify(recovery).recover(any(Selection.class), any(TransactionResult.class), any()); // 2493
    verify(recovery).rollforwardRecord(any(Selection.class), any(TransactionResult.class)); // 2494
  } // 2495

  @ParameterizedTest
  @MethodSource("isolationAndCommitType") // 2498
  void update_UpdateGivenForDeletedWhenCoordinatorStateAborted_ShouldBehaveCorrectly( // 2499
      Isolation isolation, CommitType commitType) // 2500
      throws ExecutionException, CoordinatorException, TransactionException { // 2501
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 2503
    long current = System.currentTimeMillis(); // 2504
    populatePreparedRecordAndCoordinatorStateRecord( // 2505
        storage, // 2506
        namespace1, // 2507
        TABLE_1, // 2508
        TransactionState.DELETED, // 2509
        current, // 2510
        TransactionState.ABORTED, // 2511
        commitType); // 2512

    Get get = // 2514
        Get.newBuilder() // 2515
            .namespace(namespace1) // 2516
            .table(TABLE_1) // 2517
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 2518
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 2519
            .build(); // 2520

    DistributedTransaction transaction = manager.begin(); // 2522

    // Act
    Optional<Result> result = transaction.get(get); // 2525

    // In all isolations, the rolled back record should be returned
    assertThat(result.isPresent()).isTrue(); // 2528
    assertThat(result.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 2529

    transaction.update( // 2531
        Update.newBuilder() // 2532
            .namespace(namespace1) // 2533
            .table(TABLE_1) // 2534
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 2535
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 2536
            .intValue(BALANCE, result.get().getInt(BALANCE) + 100) // 2537
            .build()); // 2538

    transaction.commit(); // 2540

    Optional<Result> actual = manager.get(get); // 2542

    // In all isolations, no anomalies occur
    assertThat(actual.isPresent()).isTrue(); // 2545
    assertThat(actual.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE + 100); // 2546

    // In all isolations, recovery should occur
    verify(recovery).recover(any(Selection.class), any(TransactionResult.class), any()); // 2549
    verify(recovery).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 2550
  } // 2551

  @ParameterizedTest
  @MethodSource("isolationAndCommitType") // 2554
  void update_UpdateGivenForDeletedWhenCoordinatorStateNotExistAndNotExpired_ShouldBehaveCorrectly( // 2555
      Isolation isolation, CommitType commitType) // 2556
      throws ExecutionException, CoordinatorException, TransactionException { // 2557
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 2559
    long prepared_at = System.currentTimeMillis(); // 2560
    populatePreparedRecordAndCoordinatorStateRecord( // 2561
        storage, namespace1, TABLE_1, TransactionState.DELETED, prepared_at, null, commitType); // 2562

    DistributedTransaction transaction = manager.begin(); // 2564

    Update update = // 2566
        Update.newBuilder() // 2567
            .namespace(namespace1) // 2568
            .table(TABLE_1) // 2569
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 2570
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 2571
            .intValue(BALANCE, 100) // 2572
            .build(); // 2573

    // Act Assert
    if (isolation == Isolation.READ_COMMITTED) { // 2576
      // In READ_COMMITTED isolation

      // UncommittedRecordException should not be thrown when trying to update
      assertThatCode(() -> transaction.update(update)).doesNotThrowAnyException(); // 2580

      // CommitConflictException should be thrown at the commit phase
      assertThatThrownBy(transaction::commit).isInstanceOf(CommitConflictException.class); // 2583
    } else { // 2584
      // In SNAPSHOT or SERIALIZABLE isolation

      // UncommittedRecordException should be thrown when trying to update
      assertThatThrownBy(() -> transaction.update(update)) // 2588
          .isInstanceOf(UncommittedRecordException.class); // 2589

      transaction.rollback(); // 2591
    } // 2592

    // In all isolations, recovery should not occur
    verify(recovery, never()).recover(any(Selection.class), any(TransactionResult.class), any()); // 2595
    verify(recovery, never()).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 2596
    verify(coordinator, never()).putState(any(Coordinator.State.class)); // 2597
  } // 2598

  @ParameterizedTest
  @MethodSource("isolationAndCommitType") // 2601
  void update_UpdateGivenForDeletedWhenCoordinatorStateNotExistAndExpired_ShouldBehaveCorrectly( // 2602
      Isolation isolation, CommitType commitType) // 2603
      throws ExecutionException, CoordinatorException, TransactionException { // 2604
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 2606
    long prepared_at = System.currentTimeMillis() - RecoveryHandler.TRANSACTION_LIFETIME_MILLIS - 1; // 2607
    String ongoingTxId = // 2608
        populatePreparedRecordAndCoordinatorStateRecord( // 2609
            storage, namespace1, TABLE_1, TransactionState.DELETED, prepared_at, null, commitType); // 2610

    Get get = // 2612
        Get.newBuilder() // 2613
            .namespace(namespace1) // 2614
            .table(TABLE_1) // 2615
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 2616
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 2617
            .build(); // 2618

    DistributedTransaction transaction = manager.begin(); // 2620

    // Act Assert
    Optional<Result> result = transaction.get(get); // 2623

    // In all isolations, the rolled back record should be returned
    assertThat(result.isPresent()).isTrue(); // 2626
    assertThat(result.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 2627

    transaction.update( // 2629
        Update.newBuilder() // 2630
            .namespace(namespace1) // 2631
            .table(TABLE_1) // 2632
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 2633
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 2634
            .intValue(BALANCE, result.get().getInt(BALANCE) + 100) // 2635
            .build()); // 2636

    transaction.commit(); // 2638

    Optional<Result> actual = manager.get(get); // 2640

    // In all isolations, no anomalies occur
    assertThat(actual.isPresent()).isTrue(); // 2643
    assertThat(actual.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE + 100); // 2644

    // In all isolations, recovery should occur
    verify(recovery).recover(any(Selection.class), any(TransactionResult.class), any()); // 2647
    verify(coordinator).putState(new Coordinator.State(ongoingTxId, TransactionState.ABORTED)); // 2648
    verify(recovery).rollbackRecord(any(Selection.class), any(TransactionResult.class)); // 2649
  } // 2650

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyMode") // 2653
  void getThenScanAndGet_CommitHappenedInBetween_BehaveCorrectly( // 2654
      Isolation isolation, boolean readOnly) throws TransactionException { // 2655
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 2657
    DistributedTransaction transaction = manager.begin(); // 2658
    transaction.put( // 2659
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 2660
    transaction.commit(); // 2661

    DistributedTransaction transaction1 = begin(manager, readOnly); // 2663
    Optional<Result> result1 = transaction1.get(prepareGet(0, 0, namespace1, TABLE_1)); // 2664

    DistributedTransaction transaction2 = manager.begin(); // 2666
    transaction2.get(prepareGet(0, 0, namespace1, TABLE_1)); // 2667
    transaction2.put( // 2668
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 2).build()); // 2669
    transaction2.commit(); // 2670

    // Act Assert
    Result result2 = transaction1.scan(prepareScan(0, 0, 0, namespace1, TABLE_1)).get(0); // 2673
    Optional<Result> result3 = transaction1.get(prepareGet(0, 0, namespace1, TABLE_1)); // 2674

    if (isolation == Isolation.READ_COMMITTED) { // 2676
      // In READ_COMMITTED isolation

      transaction1.commit(); // 2679

      // Each operation reads the committed value
      assertThat(result1).isPresent(); // 2682
      assertThat(result1.get().getInt(BALANCE)).isEqualTo(1); // 2683

      assertThat(result2.getInt(BALANCE)).isEqualTo(2); // 2685

      assertThat(result3).isPresent(); // 2687
      assertThat(result3.get().getInt(BALANCE)).isEqualTo(2); // 2688
    } else if (isolation == Isolation.SNAPSHOT) { // 2689
      // In SNAPSHOT or SERIALIZABLE isolation

      transaction1.commit(); // 2692

      // Only get reads repeatably
      assertThat(result1).isPresent(); // 2695
      assertThat(result1.get().getInt(BALANCE)).isEqualTo(1); // 2696
      assertThat(result3).isPresent(); // 2697
      assertThat(result3.get().getInt(BALANCE)).isEqualTo(1); // 2698

      // Scan reads the committed value
      assertThat(result2.getInt(BALANCE)).isEqualTo(2); // 2701
    } else { // 2702
      assert isolation == Isolation.SERIALIZABLE; // 2703

      // In SERIALIZABLE isolation, an anti-dependency should be detected
      assertThatThrownBy(transaction::commit).isInstanceOf(CommitConflictException.class); // 2706
    } // 2707
  } // 2708

  @ParameterizedTest
  @EnumSource(Isolation.class) // 2711
  void putAndCommit_PutGivenForNonExisting_ShouldCreateRecord(Isolation isolation) // 2712
      throws TransactionException { // 2713
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 2715
    int expected = INITIAL_BALANCE; // 2716
    Put put = // 2717
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, expected).build(); // 2718
    DistributedTransaction transaction = manager.begin(); // 2719

    // Act
    transaction.put(put); // 2722
    transaction.commit(); // 2723

    // Assert
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 2726
    DistributedTransaction another = manager.beginReadOnly(); // 2727
    Optional<Result> r = another.get(get); // 2728
    another.commit(); // 2729

    assertThat(r).isPresent(); // 2731
    TransactionResult result = (TransactionResult) ((FilteredResult) r.get()).getOriginalResult(); // 2732
    assertThat(getBalance(result)).isEqualTo(expected); // 2733
    assertThat(result.getState()).isEqualTo(TransactionState.COMMITTED); // 2734
    assertThat(result.getVersion()).isEqualTo(1); // 2735
  } // 2736

  @ParameterizedTest
  @EnumSource(Isolation.class) // 2739
  void putAndCommit_PutWithImplicitPreReadEnabledGivenForNonExisting_ShouldCreateRecord( // 2740
      Isolation isolation) throws TransactionException { // 2741
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 2743
    int expected = INITIAL_BALANCE; // 2744
    Put put = // 2745
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 2746
            .intValue(BALANCE, expected) // 2747
            .enableImplicitPreRead() // 2748
            .build(); // 2749
    DistributedTransaction transaction = manager.begin(); // 2750

    // Act
    transaction.put(put); // 2753
    transaction.commit(); // 2754

    // Assert
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 2757
    DistributedTransaction another = manager.beginReadOnly(); // 2758
    Optional<Result> r = another.get(get); // 2759
    another.commit(); // 2760

    assertThat(r).isPresent(); // 2762
    TransactionResult result = (TransactionResult) ((FilteredResult) r.get()).getOriginalResult(); // 2763
    assertThat(getBalance(result)).isEqualTo(expected); // 2764
    assertThat(result.getState()).isEqualTo(TransactionState.COMMITTED); // 2765
    assertThat(result.getVersion()).isEqualTo(1); // 2766
  } // 2767

  @ParameterizedTest
  @EnumSource(Isolation.class) // 2770
  void putAndCommit_PutGivenForExistingAfterRead_ShouldUpdateRecord(Isolation isolation) // 2771
      throws TransactionException, ExecutionException { // 2772
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 2774
    populateRecord(manager, namespace1, TABLE_1); // 2775
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 2776
    DistributedTransaction transaction = manager.begin(); // 2777

    // Act
    Optional<Result> result = transaction.get(get); // 2780
    assertThat(result).isPresent(); // 2781
    int expected = getBalance(result.get()) + 100; // 2782
    Put put = // 2783
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, expected).build(); // 2784
    transaction.put(put); // 2785
    transaction.commit(); // 2786

    // Assert
    verify(storage).get(any(Get.class)); // 2789

    DistributedTransaction another = manager.beginReadOnly(); // 2791
    Optional<Result> r = another.get(get); // 2792
    another.commit(); // 2793

    assertThat(r).isPresent(); // 2795
    TransactionResult actual = (TransactionResult) ((FilteredResult) r.get()).getOriginalResult(); // 2796
    assertThat(getBalance(actual)).isEqualTo(expected); // 2797
    assertThat(actual.getState()).isEqualTo(TransactionState.COMMITTED); // 2798
    assertThat(actual.getVersion()).isEqualTo(2); // 2799
  } // 2800

  @ParameterizedTest
  @EnumSource(Isolation.class) // 2803
  void putAndCommit_PutWithImplicitPreReadEnabledGivenForExisting_ShouldUpdateRecord( // 2804
      Isolation isolation) throws TransactionException, ExecutionException { // 2805
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 2807
    populateRecord(manager, namespace1, TABLE_1); // 2808
    DistributedTransaction transaction = manager.begin(); // 2809

    // Act
    int expected = INITIAL_BALANCE + 100; // 2812
    Put put = // 2813
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 2814
            .intValue(BALANCE, expected) // 2815
            .enableImplicitPreRead() // 2816
            .build(); // 2817
    transaction.put(put); // 2818
    transaction.commit(); // 2819

    // Assert
    verify(storage).get(any(Get.class)); // 2822

    DistributedTransaction another = manager.beginReadOnly(); // 2824
    Optional<Result> r = another.get(prepareGet(0, 0, namespace1, TABLE_1)); // 2825
    another.commit(); // 2826

    assertThat(r).isPresent(); // 2828
    TransactionResult actual = (TransactionResult) ((FilteredResult) r.get()).getOriginalResult(); // 2829
    assertThat(getBalance(actual)).isEqualTo(expected); // 2830
    assertThat(actual.getState()).isEqualTo(TransactionState.COMMITTED); // 2831
    assertThat(actual.getVersion()).isEqualTo(2); // 2832
  } // 2833

  @ParameterizedTest
  @EnumSource(Isolation.class) // 2836
  void putAndCommit_PutGivenForExisting_ShouldThrowCommitConflictException(Isolation isolation) // 2837
      throws TransactionException { // 2838
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 2840
    populateRecord(manager, namespace1, TABLE_1); // 2841
    DistributedTransaction transaction = manager.begin(); // 2842

    // Act Assert
    Put put = // 2845
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 2846
            .intValue(BALANCE, INITIAL_BALANCE + 100) // 2847
            .build(); // 2848
    transaction.put(put); // 2849
    assertThatThrownBy(transaction::commit).isInstanceOf(CommitConflictException.class); // 2850
  } // 2851

  @ParameterizedTest
  @EnumSource(Isolation.class) // 2854
  void putAndCommit_PutWithInsertModeEnabledGivenForNonExisting_ShouldCreateRecord( // 2855
      Isolation isolation) throws TransactionException { // 2856
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 2858
    int expected = INITIAL_BALANCE; // 2859
    Put put = // 2860
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 2861
            .intValue(BALANCE, expected) // 2862
            .enableInsertMode() // 2863
            .build(); // 2864
    DistributedTransaction transaction = manager.begin(); // 2865

    // Act
    transaction.put(put); // 2868
    transaction.commit(); // 2869

    // Assert
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 2872
    DistributedTransaction another = manager.beginReadOnly(); // 2873
    Optional<Result> r = another.get(get); // 2874
    another.commit(); // 2875

    assertThat(r).isPresent(); // 2877
    TransactionResult result = (TransactionResult) ((FilteredResult) r.get()).getOriginalResult(); // 2878
    assertThat(getBalance(result)).isEqualTo(expected); // 2879
    assertThat(result.getState()).isEqualTo(TransactionState.COMMITTED); // 2880
    assertThat(result.getVersion()).isEqualTo(1); // 2881
  } // 2882

  @ParameterizedTest
  @EnumSource(Isolation.class) // 2885
  void putAndCommit_PutWithInsertModeEnabledGivenForNonExistingAfterRead_ShouldCreateRecord( // 2886
      Isolation isolation) throws TransactionException { // 2887
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 2889
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 2890

    int expected = INITIAL_BALANCE; // 2892
    Put put = // 2893
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 2894
            .intValue(BALANCE, expected) // 2895
            .enableInsertMode() // 2896
            .build(); // 2897

    DistributedTransaction transaction = manager.begin(); // 2899

    // Act
    Optional<Result> result = transaction.get(get); // 2902
    assertThat(result).isNotPresent(); // 2903

    transaction.put(put); // 2905
    transaction.commit(); // 2906

    // Assert
    DistributedTransaction another = manager.beginReadOnly(); // 2909
    Optional<Result> r = another.get(get); // 2910
    another.commit(); // 2911

    assertThat(r).isPresent(); // 2913
    TransactionResult actual = (TransactionResult) ((FilteredResult) r.get()).getOriginalResult(); // 2914
    assertThat(getBalance(actual)).isEqualTo(expected); // 2915
    assertThat(actual.getState()).isEqualTo(TransactionState.COMMITTED); // 2916
    assertThat(actual.getVersion()).isEqualTo(1); // 2917
  } // 2918

  @ParameterizedTest
  @EnumSource(Isolation.class) // 2921
  void putAndCommit_PutWithInsertModeGivenForExistingAfterRead_ShouldThrowCommitConflictException( // 2922
      Isolation isolation) throws TransactionException { // 2923
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 2925
    populateRecord(manager, namespace1, TABLE_1); // 2926
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 2927
    DistributedTransaction transaction = manager.begin(); // 2928

    // Act Assert
    Optional<Result> result = transaction.get(get); // 2931
    assertThat(result).isPresent(); // 2932

    Put put = // 2934
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 2935
            .intValue(BALANCE, getBalance(result.get()) + 100) // 2936
            .enableInsertMode() // 2937
            .build(); // 2938
    transaction.put(put); // 2939
    assertThatThrownBy(transaction::commit).isInstanceOf(CommitConflictException.class); // 2940
  } // 2941

  private void putAndCommit_GetsAndPutsGiven_ShouldCommitProperly( // 2943
      Isolation isolation, // 2944
      String fromNamespace, // 2945
      String fromTable, // 2946
      String toNamespace, // 2947
      String toTable) // 2948
      throws TransactionException { // 2949
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 2951
    boolean differentTables = !fromNamespace.equals(toNamespace) || !fromTable.equals(toTable); // 2952

    populateRecords(manager, fromNamespace, fromTable); // 2954
    if (differentTables) { // 2955
      populateRecords(manager, toNamespace, toTable); // 2956
    } // 2957

    List<Get> fromGets = prepareGets(fromNamespace, fromTable); // 2959
    List<Get> toGets = differentTables ? prepareGets(toNamespace, toTable) : fromGets; // 2960

    int amount = 100; // 2962
    int from = 0; // 2963
    int to = NUM_TYPES; // 2964

    // Act
    prepareTransfer(manager, from, fromNamespace, fromTable, to, toNamespace, toTable, amount) // 2967
        .commit(); // 2968

    // Assert
    DistributedTransaction another = manager.beginReadOnly(); // 2971
    Optional<Result> fromResult = another.get(fromGets.get(from)); // 2972
    assertThat(fromResult).isPresent(); // 2973
    assertThat(fromResult.get().contains(BALANCE)).isTrue(); // 2974
    assertThat(fromResult.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE - amount); // 2975
    Optional<Result> toResult = another.get(toGets.get(to)); // 2976
    assertThat(toResult).isPresent(); // 2977
    assertThat(toResult.get().contains(BALANCE)).isTrue(); // 2978
    assertThat(toResult.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE + amount); // 2979
    another.commit(); // 2980
  } // 2981

  @ParameterizedTest
  @EnumSource(Isolation.class) // 2984
  void putAndCommit_GetsAndPutsForSameTableGiven_ShouldCommitProperly(Isolation isolation) // 2985
      throws TransactionException { // 2986
    putAndCommit_GetsAndPutsGiven_ShouldCommitProperly( // 2987
        isolation, namespace1, TABLE_1, namespace1, TABLE_1); // 2988
  } // 2989

  @ParameterizedTest
  @EnumSource(Isolation.class) // 2992
  void putAndCommit_GetsAndPutsForDifferentTablesGiven_ShouldCommitProperly(Isolation isolation) // 2993
      throws TransactionException { // 2994
    putAndCommit_GetsAndPutsGiven_ShouldCommitProperly( // 2995
        isolation, namespace1, TABLE_1, namespace2, TABLE_2); // 2996
  } // 2997

  private void commit_ConflictingPutsGivenForNonExisting_ShouldCommitOneAndAbortTheOther( // 2999
      Isolation isolation, String namespace1, String table1, String namespace2, String table2) // 3000
      throws TransactionException { // 3001
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 3003
    boolean differentTables = !namespace1.equals(namespace2) || !table1.equals(table2); // 3004

    int expected = INITIAL_BALANCE; // 3006
    List<Put> puts1 = preparePuts(namespace1, table1); // 3007
    List<Put> puts2 = differentTables ? preparePuts(namespace2, table2) : puts1; // 3008
    List<Get> gets1 = prepareGets(namespace1, table1); // 3009
    List<Get> gets2 = differentTables ? prepareGets(namespace2, table2) : gets1; // 3010

    int from = 0; // 3012
    int to = NUM_TYPES; // 3013
    int anotherFrom = to; // 3014
    int anotherTo = NUM_TYPES * 2; // 3015
    puts1.set(from, Put.newBuilder(puts1.get(from)).intValue(BALANCE, expected).build()); // 3016
    puts2.set(to, Put.newBuilder(puts2.get(to)).intValue(BALANCE, expected).build()); // 3017

    DistributedTransaction transaction1 = manager.begin(); // 3019
    transaction1.get(gets1.get(from)); // 3020
    transaction1.get(gets2.get(to)); // 3021
    transaction1.put(puts1.get(from)); // 3022
    transaction1.put(puts2.get(to)); // 3023

    DistributedTransaction transaction2 = manager.begin(); // 3025
    puts1.set(anotherTo, Put.newBuilder(puts1.get(anotherTo)).intValue(BALANCE, expected).build()); // 3026

    // Act Assert
    assertThatCode( // 3029
            () -> { // 3030
              transaction2.put(puts2.get(anotherFrom)); // 3031
              transaction2.put(puts1.get(anotherTo)); // 3032
              transaction2.commit(); // 3033
            }) // 3034
        .doesNotThrowAnyException(); // 3035

    assertThatThrownBy(transaction1::commit).isInstanceOf(CommitException.class); // 3037

    // Assert
    verify(commit).rollbackRecords(any(TransactionContext.class)); // 3040

    DistributedTransaction another = manager.beginReadOnly(); // 3042
    assertThat(another.get(gets1.get(from)).isPresent()).isFalse(); // 3043
    Optional<Result> toResult = another.get(gets2.get(to)); // 3044
    assertThat(toResult).isPresent(); // 3045
    assertThat(getBalance(toResult.get())).isEqualTo(expected); // 3046
    Optional<Result> anotherToResult = another.get(gets1.get(anotherTo)); // 3047
    assertThat(anotherToResult).isPresent(); // 3048
    assertThat(getBalance(anotherToResult.get())).isEqualTo(expected); // 3049
    another.commit(); // 3050
  } // 3051

  @ParameterizedTest
  @EnumSource(Isolation.class) // 3054
  void commit_ConflictingPutsForSameTableGivenForNonExisting_ShouldCommitOneAndAbortTheOther( // 3055
      Isolation isolation) throws TransactionException { // 3056
    commit_ConflictingPutsGivenForNonExisting_ShouldCommitOneAndAbortTheOther( // 3057
        isolation, namespace1, TABLE_1, namespace1, TABLE_1); // 3058
  } // 3059

  @ParameterizedTest
  @EnumSource(Isolation.class) // 3062
  void commit_ConflictingPutsForDifferentTablesGivenForNonExisting_ShouldCommitOneAndAbortTheOther( // 3063
      Isolation isolation) throws TransactionException { // 3064
    commit_ConflictingPutsGivenForNonExisting_ShouldCommitOneAndAbortTheOther( // 3065
        isolation, namespace1, TABLE_1, namespace2, TABLE_2); // 3066
  } // 3067

  private void commit_ConflictingPutAndDeleteGivenForExisting_ShouldCommitPutAndAbortDelete( // 3069
      Isolation isolation, String namespace1, String table1, String namespace2, String table2) // 3070
      throws TransactionException { // 3071
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 3073
    boolean differentTables = !namespace1.equals(namespace2) || !table1.equals(table2); // 3074

    int amount = 200; // 3076
    int from = 0; // 3077
    int to = NUM_TYPES; // 3078
    int anotherFrom = to; // 3079
    int anotherTo = NUM_TYPES * 2; // 3080

    populateRecords(manager, namespace1, table1); // 3082
    if (differentTables) { // 3083
      populateRecords(manager, namespace2, table2); // 3084
    } // 3085

    DistributedTransaction transaction = manager.begin(); // 3087
    List<Get> gets1 = prepareGets(namespace1, table1); // 3088
    List<Delete> deletes1 = prepareDeletes(namespace1, table1); // 3089
    List<Get> gets2 = differentTables ? prepareGets(namespace2, table2) : gets1; // 3090
    List<Delete> deletes2 = differentTables ? prepareDeletes(namespace2, table2) : deletes1; // 3091
    transaction.get(gets1.get(from)); // 3092
    transaction.delete(deletes1.get(from)); // 3093
    transaction.get(gets2.get(to)); // 3094
    transaction.delete(deletes2.get(to)); // 3095

    // Act Assert
    assertThatCode( // 3098
            () -> // 3099
                prepareTransfer( // 3100
                        manager, // 3101
                        anotherFrom, // 3102
                        namespace2, // 3103
                        table2, // 3104
                        anotherTo, // 3105
                        namespace1, // 3106
                        table1, // 3107
                        amount) // 3108
                    .commit()) // 3109
        .doesNotThrowAnyException(); // 3110

    assertThatThrownBy(transaction::commit).isInstanceOf(CommitException.class); // 3112

    // Assert
    verify(commit).rollbackRecords(any(TransactionContext.class)); // 3115
    DistributedTransaction another = manager.beginReadOnly(); // 3116
    Optional<Result> fromResult = another.get(gets1.get(from)); // 3117
    assertThat(fromResult).isPresent(); // 3118
    assertThat(getBalance(fromResult.get())).isEqualTo(INITIAL_BALANCE); // 3119
    Optional<Result> toResult = another.get(gets2.get(to)); // 3120
    assertThat(toResult).isPresent(); // 3121
    assertThat(getBalance(toResult.get())).isEqualTo(INITIAL_BALANCE - amount); // 3122
    Optional<Result> anotherToResult = another.get(gets1.get(anotherTo)); // 3123
    assertThat(anotherToResult).isPresent(); // 3124
    assertThat(getBalance(anotherToResult.get())).isEqualTo(INITIAL_BALANCE + amount); // 3125
    another.commit(); // 3126
  } // 3127

  @ParameterizedTest
  @EnumSource(Isolation.class) // 3130
  void commit_ConflictingPutAndDeleteForSameTableGivenForExisting_ShouldCommitPutAndAbortDelete( // 3131
      Isolation isolation) throws TransactionException { // 3132
    commit_ConflictingPutAndDeleteGivenForExisting_ShouldCommitPutAndAbortDelete( // 3133
        isolation, namespace1, TABLE_1, namespace1, TABLE_1); // 3134
  } // 3135

  @ParameterizedTest
  @EnumSource(Isolation.class) // 3138
  void // 3139
      commit_ConflictingPutAndDeleteForDifferentTableGivenForExisting_ShouldCommitPutAndAbortDelete( // 3140
          Isolation isolation) throws TransactionException { // 3141
    commit_ConflictingPutAndDeleteGivenForExisting_ShouldCommitPutAndAbortDelete( // 3142
        isolation, namespace1, TABLE_1, namespace2, TABLE_2); // 3143
  } // 3144

  private void commit_ConflictingPutsGivenForExisting_ShouldCommitOneAndAbortTheOther( // 3146
      Isolation isolation, String namespace1, String table1, String namespace2, String table2) // 3147
      throws TransactionException { // 3148
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 3150
    boolean differentTables = !namespace1.equals(namespace2) || !table1.equals(table2); // 3151

    int amount1 = 100; // 3153
    int amount2 = 200; // 3154
    int from = 0; // 3155
    int to = NUM_TYPES; // 3156
    int anotherFrom = to; // 3157
    int anotherTo = NUM_TYPES * 2; // 3158

    populateRecords(manager, namespace1, table1); // 3160
    if (differentTables) { // 3161
      populateRecords(manager, namespace2, table2); // 3162
    } // 3163

    DistributedTransaction transaction = // 3165
        prepareTransfer(manager, from, namespace1, table1, to, namespace2, table2, amount1); // 3166

    // Act Assert
    assertThatCode( // 3169
            () -> // 3170
                prepareTransfer( // 3171
                        manager, // 3172
                        anotherFrom, // 3173
                        namespace2, // 3174
                        table2, // 3175
                        anotherTo, // 3176
                        namespace1, // 3177
                        table1, // 3178
                        amount2) // 3179
                    .commit()) // 3180
        .doesNotThrowAnyException(); // 3181

    assertThatThrownBy(transaction::commit).isInstanceOf(CommitException.class); // 3183

    // Assert
    verify(commit).rollbackRecords(any(TransactionContext.class)); // 3186
    List<Get> gets1 = prepareGets(namespace1, table1); // 3187
    List<Get> gets2 = prepareGets(namespace2, table2); // 3188

    DistributedTransaction another = manager.beginReadOnly(); // 3190
    Optional<Result> fromResult = another.get(gets1.get(from)); // 3191
    assertThat(fromResult).isPresent(); // 3192
    assertThat(getBalance(fromResult.get())).isEqualTo(INITIAL_BALANCE); // 3193
    Optional<Result> toResult = another.get(gets2.get(to)); // 3194
    assertThat(toResult).isPresent(); // 3195
    assertThat(getBalance(toResult.get())).isEqualTo(INITIAL_BALANCE - amount2); // 3196
    Optional<Result> anotherToResult = another.get(gets1.get(anotherTo)); // 3197
    assertThat(anotherToResult).isPresent(); // 3198
    assertThat(getBalance(anotherToResult.get())).isEqualTo(INITIAL_BALANCE + amount2); // 3199
    another.commit(); // 3200
  } // 3201

  @ParameterizedTest
  @EnumSource(Isolation.class) // 3204
  void commit_ConflictingPutsForSameTableGivenForExisting_ShouldCommitOneAndAbortTheOther( // 3205
      Isolation isolation) throws TransactionException { // 3206
    commit_ConflictingPutsGivenForExisting_ShouldCommitOneAndAbortTheOther( // 3207
        isolation, namespace1, TABLE_1, namespace1, TABLE_1); // 3208
  } // 3209

  @ParameterizedTest
  @EnumSource(Isolation.class) // 3212
  void commit_ConflictingPutsForDifferentTablesGivenForExisting_ShouldCommitOneAndAbortTheOther( // 3213
      Isolation isolation) throws TransactionException { // 3214
    commit_ConflictingPutsGivenForExisting_ShouldCommitOneAndAbortTheOther( // 3215
        isolation, namespace1, TABLE_1, namespace2, TABLE_2); // 3216
  } // 3217

  private void commit_NonConflictingPutsGivenForExisting_ShouldCommitBoth( // 3219
      Isolation isolation, String namespace1, String table1, String namespace2, String table2) // 3220
      throws TransactionException { // 3221
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 3223
    boolean differentTables = !namespace1.equals(namespace2) || !table1.equals(table2); // 3224

    int amount1 = 100; // 3226
    int amount2 = 200; // 3227
    int from = 0; // 3228
    int to = NUM_TYPES; // 3229
    int anotherFrom = NUM_TYPES * 2; // 3230
    int anotherTo = NUM_TYPES * 3; // 3231

    populateRecords(manager, namespace1, table1); // 3233
    if (differentTables) { // 3234
      populateRecords(manager, namespace2, table2); // 3235
    } // 3236

    DistributedTransaction transaction = // 3238
        prepareTransfer(manager, from, namespace1, table1, to, namespace2, table2, amount1); // 3239

    // Act Assert
    assertThatCode( // 3242
            () -> // 3243
                prepareTransfer( // 3244
                        manager, // 3245
                        anotherFrom, // 3246
                        namespace2, // 3247
                        table2, // 3248
                        anotherTo, // 3249
                        namespace1, // 3250
                        table1, // 3251
                        amount2) // 3252
                    .commit()) // 3253
        .doesNotThrowAnyException(); // 3254

    assertThatCode(transaction::commit).doesNotThrowAnyException(); // 3256

    // Assert
    List<Get> gets1 = prepareGets(namespace1, table1); // 3259
    List<Get> gets2 = prepareGets(namespace2, table2); // 3260

    DistributedTransaction another = manager.beginReadOnly(); // 3262
    Optional<Result> fromResult = another.get(gets1.get(from)); // 3263
    assertThat(fromResult).isPresent(); // 3264
    assertThat(getBalance(fromResult.get())).isEqualTo(INITIAL_BALANCE - amount1); // 3265
    Optional<Result> toResult = another.get(gets2.get(to)); // 3266
    assertThat(toResult).isPresent(); // 3267
    assertThat(getBalance(toResult.get())).isEqualTo(INITIAL_BALANCE + amount1); // 3268
    Optional<Result> anotherFromResult = another.get(gets2.get(anotherFrom)); // 3269
    assertThat(anotherFromResult).isPresent(); // 3270
    assertThat(getBalance(anotherFromResult.get())).isEqualTo(INITIAL_BALANCE - amount2); // 3271
    Optional<Result> anotherToResult = another.get(gets1.get(anotherTo)); // 3272
    assertThat(anotherToResult).isPresent(); // 3273
    assertThat(getBalance(anotherToResult.get())).isEqualTo(INITIAL_BALANCE + amount2); // 3274
    another.commit(); // 3275
  } // 3276

  @ParameterizedTest
  @EnumSource(Isolation.class) // 3279
  void commit_NonConflictingPutsForSameTableGivenForExisting_ShouldCommitBoth(Isolation isolation) // 3280
      throws TransactionException { // 3281
    commit_NonConflictingPutsGivenForExisting_ShouldCommitBoth( // 3282
        isolation, namespace1, TABLE_1, namespace1, TABLE_1); // 3283
  } // 3284

  @ParameterizedTest
  @EnumSource(Isolation.class) // 3287
  void commit_NonConflictingPutsForDifferentTablesGivenForExisting_ShouldCommitBoth( // 3288
      Isolation isolation) throws TransactionException { // 3289
    commit_NonConflictingPutsGivenForExisting_ShouldCommitBoth( // 3290
        isolation, namespace1, TABLE_1, namespace2, TABLE_2); // 3291
  } // 3292

  @ParameterizedTest
  @EnumSource(Isolation.class) // 3295
  void putAndCommit_GetsAndPutsForSameKeyButDifferentTablesGiven_ShouldCommitBoth( // 3296
      Isolation isolation) throws TransactionException { // 3297
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 3299
    int expected = INITIAL_BALANCE; // 3300
    List<Put> puts1 = preparePuts(namespace1, TABLE_1); // 3301
    List<Put> puts2 = preparePuts(namespace2, TABLE_2); // 3302

    int from = 0; // 3304
    int to = NUM_TYPES; // 3305
    int anotherFrom = from; // 3306
    int anotherTo = to; // 3307
    puts1.set(from, Put.newBuilder(puts1.get(from)).intValue(BALANCE, expected).build()); // 3308
    puts1.set(to, Put.newBuilder(puts1.get(to)).intValue(BALANCE, expected).build()); // 3309

    DistributedTransaction transaction1 = manager.begin(); // 3311
    transaction1.put(puts1.get(from)); // 3312
    transaction1.put(puts1.get(to)); // 3313

    DistributedTransaction transaction2 = manager.begin(); // 3315
    puts2.set(from, Put.newBuilder(puts2.get(from)).intValue(BALANCE, expected).build()); // 3316
    puts2.set(to, Put.newBuilder(puts2.get(to)).intValue(BALANCE, expected).build()); // 3317

    // Act Assert
    assertThatCode( // 3320
            () -> { // 3321
              transaction2.put(puts2.get(anotherFrom)); // 3322
              transaction2.put(puts2.get(anotherTo)); // 3323
              transaction2.commit(); // 3324
            }) // 3325
        .doesNotThrowAnyException(); // 3326

    assertThatCode(transaction1::commit).doesNotThrowAnyException(); // 3328

    // Assert
    List<Get> gets1 = prepareGets(namespace1, TABLE_1); // 3331
    List<Get> gets2 = prepareGets(namespace2, TABLE_2); // 3332
    DistributedTransaction another = manager.beginReadOnly(); // 3333
    Optional<Result> fromResult = another.get(gets1.get(from)); // 3334
    assertThat(fromResult).isPresent(); // 3335
    assertThat(getBalance(fromResult.get())).isEqualTo(expected); // 3336
    Optional<Result> toResult = another.get(gets1.get(to)); // 3337
    assertThat(toResult).isPresent(); // 3338
    assertThat(getBalance(toResult.get())).isEqualTo(expected); // 3339
    Optional<Result> anotherFromResult = another.get(gets2.get(anotherFrom)); // 3340
    assertThat(anotherFromResult).isPresent(); // 3341
    assertThat(getBalance(anotherFromResult.get())).isEqualTo(expected); // 3342
    Optional<Result> anotherToResult = another.get(gets2.get(anotherTo)); // 3343
    assertThat(anotherToResult).isPresent(); // 3344
    assertThat(getBalance(anotherToResult.get())).isEqualTo(expected); // 3345
    another.commit(); // 3346
  } // 3347

  private void commit_ConflictingDeletesGivenForExisting_ShouldCommitOneAndAbortTheOther( // 3349
      Isolation isolation, String namespace1, String table1, String namespace2, String table2) // 3350
      throws TransactionException { // 3351
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 3353
    boolean differentTables = !namespace1.equals(namespace2) || !table1.equals(table2); // 3354

    int account1 = 0; // 3356
    int account2 = NUM_TYPES; // 3357
    int account3 = NUM_TYPES * 2; // 3358

    populateRecords(manager, namespace1, table1); // 3360
    if (differentTables) { // 3361
      populateRecords(manager, namespace2, table2); // 3362
    } // 3363

    DistributedTransaction transaction = // 3365
        prepareDeletes(manager, account1, namespace1, table1, account2, namespace2, table2); // 3366

    // Act
    assertThatCode( // 3369
            () -> // 3370
                prepareDeletes(manager, account2, namespace2, table2, account3, namespace1, table1) // 3371
                    .commit()) // 3372
        .doesNotThrowAnyException(); // 3373

    assertThatThrownBy(transaction::commit).isInstanceOf(CommitException.class); // 3375

    // Assert
    verify(commit).rollbackRecords(any(TransactionContext.class)); // 3378
    List<Get> gets1 = prepareGets(namespace1, table1); // 3379
    List<Get> gets2 = differentTables ? prepareGets(namespace2, table2) : gets1; // 3380

    DistributedTransaction another = manager.beginReadOnly(); // 3382
    Optional<Result> result = another.get(gets1.get(account1)); // 3383
    assertThat(result).isPresent(); // 3384
    assertThat(getBalance(result.get())).isEqualTo(INITIAL_BALANCE); // 3385
    assertThat(another.get(gets2.get(account2)).isPresent()).isFalse(); // 3386
    assertThat(another.get(gets1.get(account3)).isPresent()).isFalse(); // 3387
    another.commit(); // 3388
  } // 3389

  @ParameterizedTest
  @EnumSource(Isolation.class) // 3392
  void commit_ConflictingDeletesForSameTableGivenForExisting_ShouldCommitOneAndAbortTheOther( // 3393
      Isolation isolation) throws TransactionException { // 3394
    commit_ConflictingDeletesGivenForExisting_ShouldCommitOneAndAbortTheOther( // 3395
        isolation, namespace1, TABLE_1, namespace1, TABLE_1); // 3396
  } // 3397

  @ParameterizedTest
  @EnumSource(Isolation.class) // 3400
  void commit_ConflictingDeletesForDifferentTablesGivenForExisting_ShouldCommitOneAndAbortTheOther( // 3401
      Isolation isolation) throws TransactionException { // 3402
    commit_ConflictingDeletesGivenForExisting_ShouldCommitOneAndAbortTheOther( // 3403
        isolation, namespace1, TABLE_1, namespace2, TABLE_2); // 3404
  } // 3405

  private void commit_NonConflictingDeletesGivenForExisting_ShouldCommitBoth( // 3407
      Isolation isolation, String namespace1, String table1, String namespace2, String table2) // 3408
      throws TransactionException { // 3409
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 3411
    boolean differentTables = !namespace1.equals(namespace2) || !table1.equals(table2); // 3412

    int account1 = 0; // 3414
    int account2 = NUM_TYPES; // 3415
    int account3 = NUM_TYPES * 2; // 3416
    int account4 = NUM_TYPES * 3; // 3417

    populateRecords(manager, namespace1, table1); // 3419
    if (differentTables) { // 3420
      populateRecords(manager, namespace2, table2); // 3421
    } // 3422

    DistributedTransaction transaction = // 3424
        prepareDeletes(manager, account1, namespace1, table1, account2, namespace2, table2); // 3425

    // Act
    assertThatCode( // 3428
            () -> // 3429
                prepareDeletes(manager, account3, namespace2, table2, account4, namespace1, table1) // 3430
                    .commit()) // 3431
        .doesNotThrowAnyException(); // 3432

    assertThatCode(transaction::commit).doesNotThrowAnyException(); // 3434

    // Assert
    List<Get> gets1 = prepareGets(namespace1, table1); // 3437
    List<Get> gets2 = differentTables ? prepareGets(namespace2, table2) : gets1; // 3438
    DistributedTransaction another = manager.beginReadOnly(); // 3439
    assertThat(another.get(gets1.get(account1)).isPresent()).isFalse(); // 3440
    assertThat(another.get(gets2.get(account2)).isPresent()).isFalse(); // 3441
    assertThat(another.get(gets2.get(account3)).isPresent()).isFalse(); // 3442
    assertThat(another.get(gets1.get(account4)).isPresent()).isFalse(); // 3443
    another.commit(); // 3444
  } // 3445

  @ParameterizedTest
  @EnumSource(Isolation.class) // 3448
  void commit_NonConflictingDeletesForSameTableGivenForExisting_ShouldCommitBoth( // 3449
      Isolation isolation) throws TransactionException { // 3450
    commit_NonConflictingDeletesGivenForExisting_ShouldCommitBoth( // 3451
        isolation, namespace1, TABLE_1, namespace1, TABLE_1); // 3452
  } // 3453

  @ParameterizedTest
  @EnumSource(Isolation.class) // 3456
  void commit_NonConflictingDeletesForDifferentTablesGivenForExisting_ShouldCommitBoth( // 3457
      Isolation isolation) throws TransactionException { // 3458
    commit_NonConflictingDeletesGivenForExisting_ShouldCommitBoth( // 3459
        isolation, namespace1, TABLE_1, namespace2, TABLE_2); // 3460
  } // 3461

  private void commit_WriteSkewOnExistingRecords_ShouldBehaveCorrectly( // 3463
      Isolation isolation, String namespace1, String table1, String namespace2, String table2) // 3464
      throws TransactionException { // 3465
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 3467
    List<Put> puts = // 3468
        Arrays.asList( // 3469
            Put.newBuilder(preparePut(0, 0, namespace1, table1)).intValue(BALANCE, 1).build(), // 3470
            Put.newBuilder(preparePut(0, 1, namespace2, table2)).intValue(BALANCE, 1).build()); // 3471
    DistributedTransaction transaction = manager.begin(); // 3472
    transaction.put(puts); // 3473
    transaction.commit(); // 3474

    // Act Assert
    DistributedTransaction transaction1 = manager.begin(); // 3477
    DistributedTransaction transaction2 = manager.begin(); // 3478

    Get get1_1 = prepareGet(0, 1, namespace2, table2); // 3480
    Optional<Result> result1 = transaction1.get(get1_1); // 3481
    assertThat(result1).isPresent(); // 3482
    int current1 = getBalance(result1.get()); // 3483
    Get get1_2 = prepareGet(0, 0, namespace1, table1); // 3484
    transaction1.get(get1_2); // 3485
    Get get2_1 = prepareGet(0, 0, namespace1, table1); // 3486
    Optional<Result> result2 = transaction2.get(get2_1); // 3487
    assertThat(result2).isPresent(); // 3488
    int current2 = getBalance(result2.get()); // 3489
    Get get2_2 = prepareGet(0, 1, namespace2, table2); // 3490
    transaction2.get(get2_2); // 3491
    Put put1 = // 3492
        Put.newBuilder(preparePut(0, 0, namespace1, table1)) // 3493
            .intValue(BALANCE, current1 + 1) // 3494
            .build(); // 3495
    transaction1.put(put1); // 3496
    Put put2 = // 3497
        Put.newBuilder(preparePut(0, 1, namespace2, table2)) // 3498
            .intValue(BALANCE, current2 + 1) // 3499
            .build(); // 3500
    transaction2.put(put2); // 3501
    transaction1.commit(); // 3502

    if (isolation == Isolation.SERIALIZABLE) { // 3504
      // In SERIALIZABLE isolation, one transaction should commit and the other should throw
      // CommitConflictException

      Throwable thrown = catchThrowable(transaction2::commit); // 3508
      assertThat(thrown).isInstanceOf(CommitConflictException.class); // 3509

      transaction = manager.beginReadOnly(); // 3511
      result1 = transaction.get(get1_1); // 3512
      assertThat(result1).isPresent(); // 3513
      assertThat(getBalance(result1.get())).isEqualTo(1); // 3514
      result2 = transaction.get(get2_1); // 3515
      assertThat(result2).isPresent(); // 3516
      assertThat(getBalance(result2.get())).isEqualTo(2); // 3517
      transaction.commit(); // 3518
    } else { // 3519
      assert isolation == Isolation.READ_COMMITTED || isolation == Isolation.SNAPSHOT; // 3520

      // In READ_COMMITTED or SNAPSHOT isolation, both transactions should commit successfully

      transaction2.commit(); // 3524

      transaction = manager.beginReadOnly(); // 3526
      // The results can not be produced by executing the transactions serially
      result1 = transaction.get(get1_1); // 3528
      assertThat(result1).isPresent(); // 3529
      assertThat(getBalance(result1.get())).isEqualTo(2); // 3530
      result2 = transaction.get(get2_1); // 3531
      assertThat(result2).isPresent(); // 3532
      assertThat(getBalance(result2.get())).isEqualTo(2); // 3533
      transaction.commit(); // 3534
    } // 3535
  } // 3536

  @ParameterizedTest
  @EnumSource(Isolation.class) // 3539
  void commit_WriteSkewOnExistingRecordsInSameTable_ShouldBehaveCorrectly(Isolation isolation) // 3540
      throws TransactionException { // 3541
    commit_WriteSkewOnExistingRecords_ShouldBehaveCorrectly( // 3542
        isolation, namespace1, TABLE_1, namespace1, TABLE_1); // 3543
  } // 3544

  @ParameterizedTest
  @EnumSource(Isolation.class) // 3547
  void commit_WriteSkewOnExistingRecordsInDifferentTables_ShouldBehaveCorrectly(Isolation isolation) // 3548
      throws TransactionException { // 3549
    commit_WriteSkewOnExistingRecords_ShouldBehaveCorrectly( // 3550
        isolation, namespace1, TABLE_1, namespace2, TABLE_2); // 3551
  } // 3552

  private void commit_WriteSkewOnNonExistingRecords_ShouldBehaveCorrectly( // 3554
      Isolation isolation, String namespace1, String table1, String namespace2, String table2) // 3555
      throws TransactionException { // 3556
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 3558

    // no records

    // Act
    DistributedTransaction transaction1 = manager.begin(); // 3563
    DistributedTransaction transaction2 = manager.begin(); // 3564
    Get get1_1 = prepareGet(0, 1, namespace2, table2); // 3565
    Optional<Result> result1 = transaction1.get(get1_1); // 3566
    Get get1_2 = prepareGet(0, 0, namespace1, table1); // 3567
    transaction1.get(get1_2); // 3568
    int current1 = 0; // 3569
    Get get2_1 = prepareGet(0, 0, namespace1, table1); // 3570
    Optional<Result> result2 = transaction2.get(get2_1); // 3571
    Get get2_2 = prepareGet(0, 1, namespace2, table2); // 3572
    transaction2.get(get2_2); // 3573
    int current2 = 0; // 3574
    Put put1 = // 3575
        Put.newBuilder(preparePut(0, 0, namespace1, table1)) // 3576
            .intValue(BALANCE, current1 + 1) // 3577
            .build(); // 3578
    transaction1.put(put1); // 3579
    Put put2 = // 3580
        Put.newBuilder(preparePut(0, 1, namespace2, table2)) // 3581
            .intValue(BALANCE, current2 + 1) // 3582
            .build(); // 3583
    transaction2.put(put2); // 3584
    Throwable thrown1 = catchThrowable(transaction1::commit); // 3585
    Throwable thrown2 = catchThrowable(transaction2::commit); // 3586

    // Assert
    assertThat(result1.isPresent()).isFalse(); // 3589
    assertThat(result2.isPresent()).isFalse(); // 3590

    if (isolation == Isolation.SERIALIZABLE) { // 3592
      // In SERIALIZABLE isolation, one transaction should commit and the other should throw
      // CommitConflictException

      DistributedTransaction transaction = manager.beginReadOnly(); // 3596
      result1 = transaction.get(get1_1); // 3597
      assertThat(result1.isPresent()).isFalse(); // 3598
      result2 = transaction.get(get2_1); // 3599
      assertThat(result2.isPresent()).isTrue(); // 3600
      assertThat(getBalance(result2.get())).isEqualTo(1); // 3601
      transaction.commit(); // 3602

      assertThat(thrown1).doesNotThrowAnyException(); // 3604
      assertThat(thrown2).isInstanceOf(CommitConflictException.class); // 3605
    } else { // 3606
      assert isolation == Isolation.READ_COMMITTED || isolation == Isolation.SNAPSHOT; // 3607

      // In READ_COMMITTED or SNAPSHOT isolation, both transactions should commit successfully

      DistributedTransaction transaction = manager.beginReadOnly(); // 3611
      // The results can not be produced by executing the transactions serially
      result1 = transaction.get(get1_1); // 3613
      assertThat(result1.isPresent()).isTrue(); // 3614
      assertThat(getBalance(result1.get())).isEqualTo(1); // 3615
      result2 = transaction.get(get2_1); // 3616
      assertThat(result2.isPresent()).isTrue(); // 3617
      assertThat(getBalance(result2.get())).isEqualTo(1); // 3618
      transaction.commit(); // 3619

      assertThat(thrown1).doesNotThrowAnyException(); // 3621
      assertThat(thrown2).doesNotThrowAnyException(); // 3622
    } // 3623
  } // 3624

  @ParameterizedTest
  @EnumSource(Isolation.class) // 3627
  void commit_WriteSkewOnNonExistingRecordsInSameTable_ShouldBehaveCorrectly(Isolation isolation) // 3628
      throws TransactionException { // 3629
    commit_WriteSkewOnNonExistingRecords_ShouldBehaveCorrectly( // 3630
        isolation, namespace1, TABLE_1, namespace1, TABLE_1); // 3631
  } // 3632

  @ParameterizedTest
  @EnumSource(Isolation.class) // 3635
  void commit_WriteSkewOnNonExistingRecordsInDifferentTables_ShouldBehaveCorrectly( // 3636
      Isolation isolation) throws TransactionException { // 3637
    commit_WriteSkewOnNonExistingRecords_ShouldBehaveCorrectly( // 3638
        isolation, namespace1, TABLE_1, namespace2, TABLE_2); // 3639
  } // 3640

  @ParameterizedTest
  @EnumSource(Isolation.class) // 3643
  void commit_WriteSkewWithScanOnExistingRecords_ShouldBehaveCorrectly(Isolation isolation) // 3644
      throws TransactionException { // 3645
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 3647
    List<Put> puts = // 3648
        Arrays.asList( // 3649
            Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build(), // 3650
            Put.newBuilder(preparePut(0, 1, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 3651
    DistributedTransaction transaction = manager.begin(); // 3652
    transaction.put(puts); // 3653
    transaction.commit(); // 3654

    // Act
    DistributedTransaction transaction1 = manager.begin(); // 3657
    DistributedTransaction transaction2 = manager.begin(); // 3658
    List<Result> results1 = transaction1.scan(prepareScan(0, 0, 1, namespace1, TABLE_1)); // 3659
    int count1 = results1.size(); // 3660
    List<Result> results2 = transaction2.scan(prepareScan(0, 0, 1, namespace1, TABLE_1)); // 3661
    int count2 = results2.size(); // 3662
    Put put1 = // 3663
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, count1 + 1).build(); // 3664
    transaction1.put(put1); // 3665
    Put put2 = // 3666
        Put.newBuilder(preparePut(0, 1, namespace1, TABLE_1)).intValue(BALANCE, count2 + 1).build(); // 3667
    transaction2.put(put2); // 3668
    Throwable thrown1 = catchThrowable(transaction1::commit); // 3669
    Throwable thrown2 = catchThrowable(transaction2::commit); // 3670

    // Assert
    if (isolation == Isolation.SERIALIZABLE) { // 3673
      // In SERIALIZABLE isolation, one transaction should commit and the other should throw
      // CommitConflictException

      transaction = manager.beginReadOnly(); // 3677
      Optional<Result> result1 = transaction.get(prepareGet(0, 0, namespace1, TABLE_1)); // 3678
      assertThat(result1).isPresent(); // 3679
      assertThat(getBalance(result1.get())).isEqualTo(3); // 3680
      Optional<Result> result2 = transaction.get(prepareGet(0, 1, namespace1, TABLE_1)); // 3681
      assertThat(result2).isPresent(); // 3682
      assertThat(getBalance(result2.get())).isEqualTo(1); // 3683
      transaction.commit(); // 3684

      assertThat(thrown1).doesNotThrowAnyException(); // 3686
      assertThat(thrown2).isInstanceOf(CommitConflictException.class); // 3687
    } else { // 3688
      assert isolation == Isolation.READ_COMMITTED || isolation == Isolation.SNAPSHOT; // 3689

      // In READ_COMMITTED or SNAPSHOT isolation, both transactions should commit successfully

      transaction = manager.beginReadOnly(); // 3693
      // The results can not be produced by executing the transactions serially
      Optional<Result> result1 = transaction.get(prepareGet(0, 0, namespace1, TABLE_1)); // 3695
      assertThat(result1).isPresent(); // 3696
      assertThat(getBalance(result1.get())).isEqualTo(3); // 3697
      Optional<Result> result2 = transaction.get(prepareGet(0, 1, namespace1, TABLE_1)); // 3698
      assertThat(result2).isPresent(); // 3699
      assertThat(getBalance(result2.get())).isEqualTo(3); // 3700
      transaction.commit(); // 3701

      assertThat(thrown1).doesNotThrowAnyException(); // 3703
      assertThat(thrown2).doesNotThrowAnyException(); // 3704
    } // 3705
  } // 3706

  @ParameterizedTest
  @EnumSource(Isolation.class) // 3709
  void commit_WriteSkewWithScanOnNonExistingRecords_ShouldBehaveCorrectly(Isolation isolation) // 3710
      throws TransactionException { // 3711
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 3713

    // no records

    // Act
    DistributedTransaction transaction1 = manager.begin(); // 3718
    DistributedTransaction transaction2 = manager.begin(); // 3719
    List<Result> results1 = transaction1.scan(prepareScan(0, 0, 1, namespace1, TABLE_1)); // 3720
    int count1 = results1.size(); // 3721
    List<Result> results2 = transaction2.scan(prepareScan(0, 0, 1, namespace1, TABLE_1)); // 3722
    int count2 = results2.size(); // 3723
    Put put1 = // 3724
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, count1 + 1).build(); // 3725
    transaction1.put(put1); // 3726
    Put put2 = // 3727
        Put.newBuilder(preparePut(0, 1, namespace1, TABLE_1)).intValue(BALANCE, count2 + 1).build(); // 3728
    transaction2.put(put2); // 3729
    Throwable thrown1 = catchThrowable(transaction1::commit); // 3730
    Throwable thrown2 = catchThrowable(transaction2::commit); // 3731

    // Assert
    assertThat(results1).isEmpty(); // 3734
    assertThat(results2).isEmpty(); // 3735

    if (isolation == Isolation.SERIALIZABLE) { // 3737
      // In SERIALIZABLE isolation, one transaction should commit and the other should throw
      // CommitConflictException

      DistributedTransaction transaction = manager.beginReadOnly(); // 3741
      Optional<Result> result1 = transaction.get(prepareGet(0, 0, namespace1, TABLE_1)); // 3742
      assertThat(result1.isPresent()).isTrue(); // 3743
      assertThat(getBalance(result1.get())).isEqualTo(1); // 3744
      Optional<Result> result2 = transaction.get(prepareGet(0, 1, namespace1, TABLE_1)); // 3745
      assertThat(result2.isPresent()).isFalse(); // 3746
      transaction.commit(); // 3747

      assertThat(thrown1).doesNotThrowAnyException(); // 3749
      assertThat(thrown2).isInstanceOf(CommitConflictException.class); // 3750
    } else { // 3751
      assert isolation == Isolation.READ_COMMITTED || isolation == Isolation.SNAPSHOT; // 3752

      // In READ_COMMITTED or SNAPSHOT isolation, both transactions should commit successfully

      DistributedTransaction transaction = manager.beginReadOnly(); // 3756
      // The results can not be produced by executing the transactions serially
      Optional<Result> result1 = transaction.get(prepareGet(0, 0, namespace1, TABLE_1)); // 3758
      assertThat(result1.isPresent()).isTrue(); // 3759
      assertThat(getBalance(result1.get())).isEqualTo(1); // 3760
      Optional<Result> result2 = transaction.get(prepareGet(0, 1, namespace1, TABLE_1)); // 3761
      assertThat(result2.isPresent()).isTrue(); // 3762
      assertThat(getBalance(result2.get())).isEqualTo(1); // 3763
      transaction.commit(); // 3764

      assertThat(thrown1).doesNotThrowAnyException(); // 3766
      assertThat(thrown2).doesNotThrowAnyException(); // 3767
    } // 3768
  } // 3769

  @ParameterizedTest
  @EnumSource(Isolation.class) // 3772
  void commit_DeleteGivenWithoutRead_ShouldNotThrowAnyExceptions(Isolation isolation) // 3773
      throws TransactionException { // 3774
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 3776
    Delete delete = prepareDelete(0, 0, namespace1, TABLE_1); // 3777
    DistributedTransaction transaction = manager.begin(); // 3778

    // Act Assert
    transaction.delete(delete); // 3781
    assertThatCode(transaction::commit).doesNotThrowAnyException(); // 3782
  } // 3783

  @ParameterizedTest
  @EnumSource(Isolation.class) // 3786
  void commit_DeleteGivenForNonExisting_ShouldNotThrowAnyExceptions(Isolation isolation) // 3787
      throws TransactionException { // 3788
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 3790
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 3791
    Delete delete = prepareDelete(0, 0, namespace1, TABLE_1); // 3792
    DistributedTransaction transaction = manager.begin(); // 3793

    // Act Assert
    transaction.get(get); // 3796
    transaction.delete(delete); // 3797
    assertThatCode(transaction::commit).doesNotThrowAnyException(); // 3798
  } // 3799

  @ParameterizedTest
  @EnumSource(Isolation.class) // 3802
  void commit_DeleteGivenForExistingAfterRead_ShouldDeleteRecord(Isolation isolation) // 3803
      throws TransactionException { // 3804
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 3806
    populateRecord(manager, namespace1, TABLE_1); // 3807
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 3808
    Delete delete = prepareDelete(0, 0, namespace1, TABLE_1); // 3809
    DistributedTransaction transaction = manager.begin(); // 3810

    // Act
    Optional<Result> result = transaction.get(get); // 3813
    transaction.delete(delete); // 3814
    transaction.commit(); // 3815

    // Assert
    assertThat(result.isPresent()).isTrue(); // 3818
    DistributedTransaction another = manager.beginReadOnly(); // 3819
    assertThat(another.get(get).isPresent()).isFalse(); // 3820
    another.commit(); // 3821
  } // 3822

  @ParameterizedTest
  @EnumSource(Isolation.class) // 3825
  void putAndCommit_DeleteGivenInBetweenTransactions_ShouldProduceSerializableResults( // 3826
      Isolation isolation) throws TransactionException { // 3827
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 3829
    DistributedTransaction transaction = manager.begin(); // 3830
    transaction.put( // 3831
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 2).build()); // 3832
    transaction.commit(); // 3833

    // Act
    DistributedTransaction transaction1 = manager.begin(); // 3836
    Optional<Result> result1 = transaction1.get(prepareGet(0, 0, namespace1, TABLE_1)); // 3837
    int balance1 = 0; // 3838
    if (result1.isPresent()) { // 3839
      balance1 = getBalance(result1.get()); // 3840
    } // 3841
    transaction1.put( // 3842
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 3843
            .intValue(BALANCE, balance1 + 1) // 3844
            .build()); // 3845

    DistributedTransaction transaction2 = manager.begin(); // 3847
    transaction2.get(prepareGet(0, 0, namespace1, TABLE_1)); // 3848
    transaction2.delete(prepareDelete(0, 0, namespace1, TABLE_1)); // 3849
    transaction2.commit(); // 3850

    // the same transaction processing as transaction1
    DistributedTransaction transaction3 = manager.begin(); // 3853
    Optional<Result> result3 = transaction3.get(prepareGet(0, 0, namespace1, TABLE_1)); // 3854
    int balance3 = 0; // 3855
    if (result3.isPresent()) { // 3856
      balance3 = getBalance(result3.get()); // 3857
    } // 3858
    transaction3.put( // 3859
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 3860
            .intValue(BALANCE, balance3 + 1) // 3861
            .build()); // 3862
    transaction3.commit(); // 3863

    Throwable thrown = catchThrowable(transaction1::commit); // 3865

    // Assert
    assertThat(thrown).isInstanceOf(CommitConflictException.class); // 3868
    transaction = manager.beginReadOnly(); // 3869
    Optional<Result> result = transaction.get(prepareGet(0, 0, namespace1, TABLE_1)); // 3870
    transaction.commit(); // 3871
    assertThat(result).isPresent(); // 3872
    assertThat(getBalance(result.get())).isEqualTo(1); // 3873
  } // 3874

  @ParameterizedTest
  @EnumSource(Isolation.class) // 3877
  void deleteAndCommit_DeleteGivenInBetweenTransactions_ShouldProduceSerializableResults( // 3878
      Isolation isolation) throws TransactionException { // 3879
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 3881
    DistributedTransaction transaction = manager.begin(); // 3882
    transaction.put( // 3883
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 2).build()); // 3884
    transaction.commit(); // 3885

    // Act
    DistributedTransaction transaction1 = manager.begin(); // 3888
    transaction1.get(prepareGet(0, 0, namespace1, TABLE_1)); // 3889
    transaction1.delete(prepareDelete(0, 0, namespace1, TABLE_1)); // 3890

    DistributedTransaction transaction2 = manager.begin(); // 3892
    transaction2.get(prepareGet(0, 0, namespace1, TABLE_1)); // 3893
    transaction2.delete(prepareDelete(0, 0, namespace1, TABLE_1)); // 3894
    transaction2.commit(); // 3895

    // the same transaction processing as transaction1
    DistributedTransaction transaction3 = manager.begin(); // 3898
    Optional<Result> result3 = transaction3.get(prepareGet(0, 0, namespace1, TABLE_1)); // 3899
    int balance3 = 0; // 3900
    if (result3.isPresent()) { // 3901
      balance3 = getBalance(result3.get()); // 3902
    } // 3903
    transaction3.put( // 3904
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 3905
            .intValue(BALANCE, balance3 + 1) // 3906
            .build()); // 3907
    transaction3.commit(); // 3908

    Throwable thrown = catchThrowable(transaction1::commit); // 3910

    // Assert
    assertThat(thrown).isInstanceOf(CommitConflictException.class); // 3913
    transaction = manager.beginReadOnly(); // 3914
    Optional<Result> result = transaction.get(prepareGet(0, 0, namespace1, TABLE_1)); // 3915
    transaction.commit(); // 3916
    assertThat(result).isPresent(); // 3917
    assertThat(getBalance(result.get())).isEqualTo(1); // 3918
  } // 3919

  @ParameterizedTest
  @EnumSource(Isolation.class) // 3922
  void get_PutThenGetWithoutConjunctionReturnEmptyFromStorage_ShouldReturnResult( // 3923
      Isolation isolation) throws TransactionException { // 3924
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 3926
    DistributedTransaction transaction = manager.begin(); // 3927

    // Act
    transaction.put( // 3930
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 3931
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 3932
    Optional<Result> result = transaction.get(get); // 3933
    assertThatCode(transaction::commit).doesNotThrowAnyException(); // 3934

    // Assert
    assertThat(result).isPresent(); // 3937
    assertThat(getBalance(result.get())).isEqualTo(1); // 3938
  } // 3939

  @ParameterizedTest
  @EnumSource(Isolation.class) // 3942
  void get_PutThenGetWithConjunctionReturnEmptyFromStorageAndMatchedWithPut_ShouldReturnResult( // 3943
      Isolation isolation) throws TransactionException { // 3944
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 3946
    DistributedTransaction transaction = manager.begin(); // 3947

    // Act
    transaction.put( // 3950
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 3951
    Get get = // 3952
        Get.newBuilder(prepareGet(0, 0, namespace1, TABLE_1)) // 3953
            .where(column(BALANCE).isEqualToInt(1)) // 3954
            .build(); // 3955
    Optional<Result> result = transaction.get(get); // 3956
    assertThatCode(transaction::commit).doesNotThrowAnyException(); // 3957

    // Assert
    assertThat(result).isPresent(); // 3960
    assertThat(getBalance(result.get())).isEqualTo(1); // 3961
  } // 3962

  @ParameterizedTest
  @EnumSource(Isolation.class) // 3965
  void get_PutThenGetWithConjunctionReturnEmptyFromStorageAndUnmatchedWithPut_ShouldReturnEmpty( // 3966
      Isolation isolation) throws TransactionException { // 3967
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 3969
    DistributedTransaction transaction = manager.begin(); // 3970

    // Act
    transaction.put( // 3973
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 3974
    Get get = // 3975
        Get.newBuilder(prepareGet(0, 0, namespace1, TABLE_1)) // 3976
            .where(column(BALANCE).isEqualToInt(0)) // 3977
            .build(); // 3978
    Optional<Result> result = transaction.get(get); // 3979
    assertThatCode(transaction::commit).doesNotThrowAnyException(); // 3980

    // Assert
    assertThat(result).isNotPresent(); // 3983
  } // 3984

  @ParameterizedTest
  @EnumSource(Isolation.class) // 3987
  void get_PutThenGetWithConjunctionReturnResultFromStorageAndMatchedWithPut_ShouldReturnResult( // 3988
      Isolation isolation) throws TransactionException { // 3989
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 3991
    populateRecord(manager, namespace1, TABLE_1); // 3992
    DistributedTransaction transaction = manager.begin(); // 3993
    Put put = Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build(); // 3994
    Get get = // 3995
        Get.newBuilder(prepareGet(0, 0, namespace1, TABLE_1)) // 3996
            .where(column(BALANCE).isLessThanOrEqualToInt(INITIAL_BALANCE)) // 3997
            .build(); // 3998

    // Act
    transaction.put(put); // 4001
    Optional<Result> result = transaction.get(get); // 4002
    assertThatCode(transaction::commit).doesNotThrowAnyException(); // 4003

    // Assert
    assertThat(result).isPresent(); // 4006
    assertThat(getBalance(result.get())).isEqualTo(1); // 4007
  } // 4008

  @ParameterizedTest
  @EnumSource(Isolation.class) // 4011
  void get_PutThenGetWithConjunctionReturnResultFromStorageButUnmatchedWithPut_ShouldReturnEmpty( // 4012
      Isolation isolation) throws TransactionException { // 4013
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 4015
    populateRecord(manager, namespace1, TABLE_1); // 4016
    DistributedTransaction transaction = manager.begin(); // 4017
    Put put = Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build(); // 4018
    Get get = // 4019
        Get.newBuilder(prepareGet(0, 0, namespace1, TABLE_1)) // 4020
            .where(column(BALANCE).isEqualToInt(0)) // 4021
            .build(); // 4022

    // Act
    transaction.put(put); // 4025
    Optional<Result> result = transaction.get(get); // 4026
    assertThat(catchThrowable(transaction::commit)).isInstanceOf(CommitConflictException.class); // 4027
    transaction.rollback(); // 4028

    // Assert
    assertThat(result).isNotPresent(); // 4031
  } // 4032

  @ParameterizedTest
  @EnumSource(Isolation.class) // 4035
  void get_DeleteCalledBefore_ShouldReturnEmpty(Isolation isolation) throws TransactionException { // 4036
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 4038
    DistributedTransaction transaction = manager.begin(); // 4039
    transaction.put( // 4040
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 4041
    transaction.commit(); // 4042

    // Act
    DistributedTransaction transaction1 = manager.begin(); // 4045
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 4046
    Optional<Result> resultBefore = transaction1.get(get); // 4047
    transaction1.delete(prepareDelete(0, 0, namespace1, TABLE_1)); // 4048
    Optional<Result> resultAfter = transaction1.get(get); // 4049
    assertThatCode(transaction1::commit).doesNotThrowAnyException(); // 4050

    // Assert
    assertThat(resultBefore.isPresent()).isTrue(); // 4053
    assertThat(resultAfter.isPresent()).isFalse(); // 4054
  } // 4055

  @ParameterizedTest
  @EnumSource(Isolation.class) // 4058
  void delete_PutCalledBefore_ShouldDelete(Isolation isolation) throws TransactionException { // 4059
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 4061
    DistributedTransaction transaction = manager.begin(); // 4062
    transaction.put( // 4063
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 4064
    transaction.commit(); // 4065

    // Act
    DistributedTransaction transaction1 = manager.begin(); // 4068
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 4069
    Optional<Result> resultBefore = transaction1.get(get); // 4070
    transaction1.put( // 4071
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 2).build()); // 4072
    transaction1.delete(prepareDelete(0, 0, namespace1, TABLE_1)); // 4073
    assertThatCode(transaction1::commit).doesNotThrowAnyException(); // 4074

    // Assert
    DistributedTransaction transaction2 = manager.beginReadOnly(); // 4077
    Optional<Result> resultAfter = transaction2.get(get); // 4078
    transaction2.commit(); // 4079
    assertThat(resultBefore.isPresent()).isTrue(); // 4080
    assertThat(resultAfter.isPresent()).isFalse(); // 4081
  } // 4082

  @ParameterizedTest
  @EnumSource(Isolation.class) // 4085
  void put_DeleteCalledBefore_ShouldThrowIllegalArgumentException(Isolation isolation) // 4086
      throws TransactionException { // 4087
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 4089
    DistributedTransaction transaction = manager.begin(); // 4090
    transaction.put( // 4091
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 4092
    transaction.commit(); // 4093

    // Act
    DistributedTransaction transaction1 = manager.begin(); // 4096
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 4097
    transaction1.get(get); // 4098
    transaction1.delete(prepareDelete(0, 0, namespace1, TABLE_1)); // 4099
    Throwable thrown = // 4100
        catchThrowable( // 4101
            () -> // 4102
                transaction1.put( // 4103
                    Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 4104
                        .intValue(BALANCE, 2) // 4105
                        .build())); // 4106
    transaction1.rollback(); // 4107

    // Assert
    assertThat(thrown).isInstanceOf(IllegalArgumentException.class); // 4110
  } // 4111

  @ParameterizedTest
  @EnumSource(Isolation.class) // 4114
  void scan_OverlappingPutGivenBefore_ShouldThrowIllegalArgumentException(Isolation isolation) // 4115
      throws TransactionException { // 4116
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 4118
    DistributedTransaction transaction = manager.begin(); // 4119
    transaction.put( // 4120
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 4121

    // Act
    Scan scan = prepareScan(0, 0, 0, namespace1, TABLE_1); // 4124
    Throwable thrown = catchThrowable(() -> transaction.scan(scan)); // 4125
    transaction.rollback(); // 4126

    // Assert
    assertThat(thrown).isInstanceOf(IllegalArgumentException.class); // 4129
  } // 4130

  @ParameterizedTest
  @EnumSource(Isolation.class) // 4133
  void scan_NonOverlappingPutGivenBefore_ShouldScan(Isolation isolation) // 4134
      throws TransactionException { // 4135
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 4137
    DistributedTransaction transaction = manager.begin(); // 4138
    transaction.put( // 4139
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 4140

    // Act
    Scan scan = prepareScan(0, 1, 1, namespace1, TABLE_1); // 4143
    Throwable thrown = catchThrowable(() -> transaction.scan(scan)); // 4144
    transaction.commit(); // 4145

    // Assert
    assertThat(thrown).doesNotThrowAnyException(); // 4148
  } // 4149

  @ParameterizedTest
  @EnumSource(Isolation.class) // 4152
  void scan_PutWithOverlappedClusteringKeyAndNonOverlappedConjunctionsGivenBefore_ShouldScan( // 4153
      Isolation isolation) throws TransactionException { // 4154
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 4156
    DistributedTransaction transaction = manager.begin(); // 4157
    transaction.put( // 4158
        Put.newBuilder(preparePut(0, 1, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 4159
    Scan scan = // 4160
        Scan.newBuilder() // 4161
            .namespace(namespace1) // 4162
            .table(TABLE_1) // 4163
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 4164
            .start(Key.ofInt(ACCOUNT_TYPE, 0)) // 4165
            .where(column(BALANCE).isNotEqualToInt(1)) // 4166
            .build(); // 4167

    // Act
    Throwable thrown = catchThrowable(() -> transaction.scan(scan)); // 4170
    transaction.commit(); // 4171

    // Assert
    assertThat(thrown).doesNotThrowAnyException(); // 4174
  } // 4175

  @ParameterizedTest
  @EnumSource(Isolation.class) // 4178
  void scan_NonOverlappingPutGivenButOverlappingPutExists_ShouldThrowIllegalArgumentException( // 4179
      Isolation isolation) throws TransactionException { // 4180
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 4182
    populateRecords(manager, namespace1, TABLE_1); // 4183
    DistributedTransaction transaction = manager.begin(); // 4184
    transaction.put( // 4185
        Put.newBuilder(preparePut(0, 1, namespace1, TABLE_1)).intValue(BALANCE, 9999).build()); // 4186
    Scan scan = // 4187
        Scan.newBuilder(prepareScan(0, 1, 1, namespace1, TABLE_1)) // 4188
            .where(column(BALANCE).isLessThanOrEqualToInt(INITIAL_BALANCE)) // 4189
            .build(); // 4190

    // Act
    Throwable thrown = catchThrowable(() -> transaction.scan(scan)); // 4193
    transaction.rollback(); // 4194

    // Assert
    assertThat(thrown).isInstanceOf(IllegalArgumentException.class); // 4197
  } // 4198

  @ParameterizedTest
  @EnumSource(Isolation.class) // 4201
  void scan_OverlappingPutWithConjunctionsGivenBefore_ShouldThrowIllegalArgumentException( // 4202
      Isolation isolation) throws TransactionException { // 4203
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 4205
    DistributedTransaction transaction = manager.begin(); // 4206
    transaction.put( // 4207
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 4208
            .intValue(BALANCE, 999) // 4209
            .textValue(SOME_COLUMN, "aaa") // 4210
            .build()); // 4211
    Scan scan = // 4212
        Scan.newBuilder(prepareScan(0, namespace1, TABLE_1)) // 4213
            .where(column(BALANCE).isLessThanInt(1000)) // 4214
            .and(column(SOME_COLUMN).isEqualToText("aaa")) // 4215
            .build(); // 4216

    // Act
    Throwable thrown = catchThrowable(() -> transaction.scan(scan)); // 4219
    transaction.rollback(); // 4220

    // Assert
    assertThat(thrown).isInstanceOf(IllegalArgumentException.class); // 4223
  } // 4224

  @ParameterizedTest
  @EnumSource(Isolation.class) // 4227
  public void // 4228
      scanWithIndex_PutWithOverlappedIndexKeyAndNonOverlappedConjunctionsGivenBefore_ShouldScan( // 4229
          Isolation isolation) throws TransactionException { // 4230
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 4232
    DistributedTransaction transaction = manager.begin(); // 4233
    transaction.put( // 4234
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 4235
            .intValue(BALANCE, 1) // 4236
            .textValue(SOME_COLUMN, "aaa") // 4237
            .build()); // 4238
    Scan scan = // 4239
        Scan.newBuilder(prepareScanWithIndex(namespace1, TABLE_1, 1)) // 4240
            .where(column(SOME_COLUMN).isGreaterThanText("aaa")) // 4241
            .build(); // 4242

    // Act
    Throwable thrown = catchThrowable(() -> transaction.scan(scan)); // 4245

    // Assert
    if (isolation == Isolation.SERIALIZABLE) { // 4248
      // Index scans are not allowed in SERIALIZABLE isolation
      assertThat(thrown).isInstanceOf(IllegalArgumentException.class); // 4250
      transaction.rollback(); // 4251
    } else { // 4252
      assertThat(thrown).doesNotThrowAnyException(); // 4253
      transaction.commit(); // 4254
    } // 4255
  } // 4256

  @ParameterizedTest
  @EnumSource(Isolation.class) // 4259
  public void // 4260
      scanWithIndex_OverlappingPutWithNonIndexedColumnGivenBefore_ShouldThrowIllegalArgumentException( // 4261
          Isolation isolation) throws TransactionException { // 4262
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 4264
    populateRecord(manager, namespace1, TABLE_1); // 4265
    DistributedTransaction transaction = manager.begin(); // 4266
    transaction.put( // 4267
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 4268
            .textValue(SOME_COLUMN, "aaa") // 4269
            .build()); // 4270

    // Act
    Scan scan = prepareScanWithIndex(namespace1, TABLE_1, INITIAL_BALANCE); // 4273
    Throwable thrown = catchThrowable(() -> transaction.scan(scan)); // 4274
    transaction.rollback(); // 4275

    // Assert
    assertThat(thrown).isInstanceOf(IllegalArgumentException.class); // 4278
  } // 4279

  @ParameterizedTest
  @EnumSource(Isolation.class) // 4282
  public void // 4283
      scanWithIndex_NonOverlappingPutWithIndexedColumnGivenBefore_ShouldThrowIllegalArgumentException( // 4284
          Isolation isolation) throws TransactionException { // 4285
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 4287
    populateRecord(manager, namespace1, TABLE_1); // 4288
    DistributedTransaction transaction = manager.begin(); // 4289
    transaction.put( // 4290
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 999).build()); // 4291

    // Act
    Scan scan = prepareScanWithIndex(namespace1, TABLE_1, INITIAL_BALANCE); // 4294
    Throwable thrown = catchThrowable(() -> transaction.scan(scan)); // 4295
    transaction.rollback(); // 4296

    // Assert
    assertThat(thrown).isInstanceOf(IllegalArgumentException.class); // 4299
  } // 4300

  @ParameterizedTest
  @EnumSource(Isolation.class) // 4303
  public void // 4304
      scanWithIndex_OverlappingPutWithIndexedColumnGivenBefore_ShouldThrowIllegalArgumentException( // 4305
          Isolation isolation) throws TransactionException { // 4306
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 4308
    populateRecord(manager, namespace1, TABLE_1); // 4309
    DistributedTransaction transaction = manager.begin(); // 4310
    transaction.put( // 4311
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 999).build()); // 4312

    // Act
    Scan scan = prepareScanWithIndex(namespace1, TABLE_1, 999); // 4315
    Throwable thrown = catchThrowable(() -> transaction.scan(scan)); // 4316
    transaction.rollback(); // 4317

    // Assert
    assertThat(thrown).isInstanceOf(IllegalArgumentException.class); // 4320
  } // 4321

  @ParameterizedTest
  @EnumSource(Isolation.class) // 4324
  public void // 4325
      scanWithIndex_OverlappingPutWithIndexedColumnAndConjunctionsGivenBefore_ShouldThrowIllegalArgumentException( // 4326
          Isolation isolation) throws TransactionException { // 4327
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 4329
    DistributedTransaction transaction = manager.begin(); // 4330
    transaction.put( // 4331
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)) // 4332
            .intValue(BALANCE, 999) // 4333
            .textValue(SOME_COLUMN, "aaa") // 4334
            .build()); // 4335
    Scan scan = // 4336
        Scan.newBuilder(prepareScanWithIndex(namespace1, TABLE_1, 999)) // 4337
            .where(column(BALANCE).isLessThanInt(1000)) // 4338
            .and(column(SOME_COLUMN).isEqualToText("aaa")) // 4339
            .build(); // 4340

    // Act
    Throwable thrown = catchThrowable(() -> transaction.scan(scan)); // 4343
    transaction.rollback(); // 4344

    // Assert
    assertThat(thrown).isInstanceOf(IllegalArgumentException.class); // 4347
  } // 4348

  @ParameterizedTest
  @EnumSource(Isolation.class) // 4351
  void scan_DeleteGivenBefore_ShouldThrowIllegalArgumentException(Isolation isolation) // 4352
      throws TransactionException { // 4353
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 4355
    DistributedTransaction transaction = manager.begin(); // 4356
    transaction.put( // 4357
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 4358
    transaction.put( // 4359
        Put.newBuilder(preparePut(0, 1, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 4360
    transaction.commit(); // 4361

    // Act Assert
    DistributedTransaction transaction1 = manager.begin(); // 4364
    transaction1.delete(prepareDelete(0, 0, namespace1, TABLE_1)); // 4365
    Scan scan = prepareScan(0, 0, 1, namespace1, TABLE_1); // 4366
    assertThatThrownBy(() -> transaction1.scan(scan)).isInstanceOf(IllegalArgumentException.class); // 4367
    transaction1.rollback(); // 4368
  } // 4369

  @ParameterizedTest
  @EnumSource(Isolation.class) // 4372
  void scanAll_DeleteGivenBefore_ShouldThrowIllegalArgumentException(Isolation isolation) // 4373
      throws TransactionException { // 4374
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 4376
    DistributedTransaction transaction = manager.begin(); // 4377
    transaction.put( // 4378
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 4379
    transaction.put( // 4380
        Put.newBuilder(preparePut(0, 1, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 4381
    transaction.commit(); // 4382

    // Act Assert
    DistributedTransaction transaction1 = manager.begin(); // 4385
    transaction1.delete(prepareDelete(0, 0, namespace1, TABLE_1)); // 4386
    Scan scanAll = prepareScanAll(namespace1, TABLE_1); // 4387
    assertThatThrownBy(() -> transaction1.scan(scanAll)) // 4388
        .isInstanceOf(IllegalArgumentException.class); // 4389
    transaction1.rollback(); // 4390
  } // 4391

  @ParameterizedTest
  @EnumSource(Isolation.class) // 4394
  void scanAll_NonOverlappingPutGivenBefore_ShouldScanAll(Isolation isolation) // 4395
      throws TransactionException { // 4396
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 4398
    DistributedTransaction transaction = manager.begin(); // 4399
    transaction.put( // 4400
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 4401

    // Act
    Scan scanAll = prepareScanAll(namespace2, TABLE_2); // 4404
    Throwable thrown = catchThrowable(() -> transaction.scan(scanAll)); // 4405
    transaction.commit(); // 4406

    // Assert
    assertThat(thrown).doesNotThrowAnyException(); // 4409
  } // 4410

  @ParameterizedTest
  @EnumSource(Isolation.class) // 4413
  void scanAll_OverlappingPutGivenBefore_ShouldThrowIllegalArgumentException(Isolation isolation) // 4414
      throws TransactionException { // 4415
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 4417
    DistributedTransaction transaction = manager.begin(); // 4418
    transaction.put( // 4419
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 4420

    // Act
    Scan scanAll = prepareScanAll(namespace1, TABLE_1); // 4423
    Throwable thrown = catchThrowable(() -> transaction.scan(scanAll)); // 4424
    transaction.rollback(); // 4425

    // Assert
    assertThat(thrown).isInstanceOf(IllegalArgumentException.class); // 4428
  } // 4429

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyMode") // 4432
  void scanAll_ScanAllGivenForCommittedRecord_ShouldReturnRecord( // 4433
      Isolation isolation, boolean readOnly) throws TransactionException { // 4434
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 4436
    populateRecords(manager, namespace1, TABLE_1); // 4437
    DistributedTransaction transaction = begin(manager, readOnly); // 4438
    Scan scanAll = Scan.newBuilder(prepareScanAll(namespace1, TABLE_1)).limit(1).build(); // 4439

    // Act
    List<Result> results = transaction.scan(scanAll); // 4442
    transaction.commit(); // 4443

    // Assert
    assertThat(results.size()).isEqualTo(1); // 4446
    assertThat( // 4447
            ((TransactionResult) ((FilteredResult) results.get(0)).getOriginalResult()).getState()) // 4448
        .isEqualTo(TransactionState.COMMITTED); // 4449
  } // 4450

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyMode") // 4453
  void scanAll_ScanAllGivenForNonExisting_ShouldReturnEmpty(Isolation isolation, boolean readOnly) // 4454
      throws TransactionException { // 4455
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 4457
    DistributedTransaction putTransaction = manager.begin(); // 4458
    putTransaction.put(preparePut(0, 0, namespace1, TABLE_1)); // 4459
    putTransaction.commit(); // 4460

    DistributedTransaction transaction = begin(manager, readOnly); // 4462
    Scan scanAll = prepareScanAll(namespace2, TABLE_2); // 4463

    // Act
    List<Result> results = transaction.scan(scanAll); // 4466
    transaction.commit(); // 4467

    // Assert
    assertThat(results.size()).isEqualTo(0); // 4470
  } // 4471

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyMode") // 4474
  void get_GetWithMatchedConjunctionsGivenForCommittedRecord_ShouldReturnRecord( // 4475
      Isolation isolation, boolean readOnly) throws TransactionException { // 4476
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 4478
    populateRecord(manager, namespace1, TABLE_1); // 4479
    DistributedTransaction transaction = begin(manager, readOnly); // 4480
    Get get = // 4481
        Get.newBuilder(prepareGet(0, 0, namespace1, TABLE_1)) // 4482
            .where(column(BALANCE).isEqualToInt(INITIAL_BALANCE)) // 4483
            .and(column(SOME_COLUMN).isNullText()) // 4484
            .build(); // 4485

    // Act
    Optional<Result> result = transaction.get(get); // 4488
    transaction.commit(); // 4489

    // Assert
    assertThat(result.isPresent()).isTrue(); // 4492
    assertThat(result.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 4493
    assertThat(result.get().getInt(ACCOUNT_TYPE)).isEqualTo(0); // 4494
    assertThat(getBalance(result.get())).isEqualTo(INITIAL_BALANCE); // 4495
    assertThat(result.get().getText(SOME_COLUMN)).isNull(); // 4496
  } // 4497

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyMode") // 4500
  void get_GetWithUnmatchedConjunctionsGivenForCommittedRecord_ShouldReturnEmpty( // 4501
      Isolation isolation, boolean readOnly) throws TransactionException { // 4502
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 4504
    populateRecord(manager, namespace1, TABLE_1); // 4505
    DistributedTransaction transaction = begin(manager, readOnly); // 4506
    Get get = // 4507
        Get.newBuilder(prepareGet(0, 0, namespace1, TABLE_1)) // 4508
            .where(column(BALANCE).isEqualToInt(INITIAL_BALANCE)) // 4509
            .and(column(SOME_COLUMN).isEqualToText("aaa")) // 4510
            .build(); // 4511

    // Act
    Optional<Result> result = transaction.get(get); // 4514
    transaction.commit(); // 4515

    // Assert
    assertThat(result.isPresent()).isFalse(); // 4518
  } // 4519

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyMode") // 4522
  void scan_CalledTwiceWithSameConditionsAndUpdateForHappenedInBetween_ShouldBehaveCorrectly( // 4523
      Isolation isolation, boolean readOnly) throws TransactionException { // 4524
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 4526
    DistributedTransaction transaction = manager.begin(); // 4527
    transaction.put( // 4528
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 4529
    transaction.commit(); // 4530

    // Act Assert
    DistributedTransaction transaction1 = begin(manager, readOnly); // 4533
    Scan scan = // 4534
        Scan.newBuilder() // 4535
            .namespace(namespace1) // 4536
            .table(TABLE_1) // 4537
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 4538
            .start(Key.ofInt(ACCOUNT_TYPE, 0)) // 4539
            .where(column(BALANCE).isEqualToInt(1)) // 4540
            .build(); // 4541
    List<Result> result1 = transaction1.scan(scan); // 4542

    // The record is updated by another transaction
    manager.update( // 4545
        Update.newBuilder() // 4546
            .namespace(namespace1) // 4547
            .table(TABLE_1) // 4548
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 4549
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 4550
            .intValue(BALANCE, 0) // 4551
            .build()); // 4552

    List<Result> result2 = transaction1.scan(scan); // 4554

    if (isolation == Isolation.READ_COMMITTED) { // 4556
      // In READ_COMMITTED isolation

      transaction1.commit(); // 4559

      // The first scan should return the record
      assertThat(result1.size()).isEqualTo(1); // 4562
      assertThat(result1.get(0).getInt(BALANCE)).isEqualTo(1); // 4563

      // The second scan should return empty as the record was updated
      assertThat(result2).isEmpty(); // 4566
    } else if (isolation == Isolation.SNAPSHOT) { // 4567
      // In SNAPSHOT isolation

      transaction1.commit(); // 4570

      // Both scans should return the same result
      assertThat(result1.size()).isEqualTo(1); // 4573
      assertThat(result2.size()).isEqualTo(1); // 4574
      assertThat(result1.get(0)).isEqualTo(result2.get(0)); // 4575
    } else { // 4576
      assert isolation == Isolation.SERIALIZABLE; // 4577

      // In SERIALIZABLE isolation, an anti-dependency should be detected
      assertThatThrownBy(transaction1::commit).isInstanceOf(CommitConflictException.class); // 4580
    } // 4581
  } // 4582

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyMode") // 4585
  void scan_CalledTwiceWithDifferentConditionsAndUpdateHappenedInBetween_ShouldBehaveCorrectly( // 4586
      Isolation isolation, boolean readOnly) throws TransactionException { // 4587
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 4589
    DistributedTransaction transaction = manager.begin(); // 4590
    transaction.put( // 4591
        Put.newBuilder(preparePut(0, 0, namespace1, TABLE_1)).intValue(BALANCE, 1).build()); // 4592
    transaction.commit(); // 4593

    DistributedTransaction transaction1 = begin(manager, readOnly); // 4595
    Scan scan1 = // 4596
        Scan.newBuilder() // 4597
            .namespace(namespace1) // 4598
            .table(TABLE_1) // 4599
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 4600
            .start(Key.ofInt(ACCOUNT_TYPE, 0)) // 4601
            .where(column(BALANCE).isEqualToInt(1)) // 4602
            .build(); // 4603
    Scan scan2 = // 4604
        Scan.newBuilder() // 4605
            .namespace(namespace1) // 4606
            .table(TABLE_1) // 4607
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 4608
            .start(Key.ofInt(ACCOUNT_TYPE, 0)) // 4609
            .where(column(BALANCE).isGreaterThanInt(1)) // 4610
            .build(); // 4611

    // Act Assert
    List<Result> result1 = transaction1.scan(scan1); // 4614

    // The record is updated by another transaction
    manager.update( // 4617
        Update.newBuilder() // 4618
            .namespace(namespace1) // 4619
            .table(TABLE_1) // 4620
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 4621
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 4622
            .intValue(BALANCE, 2) // 4623
            .build()); // 4624

    List<Result> result2 = transaction1.scan(scan2); // 4626

    if (isolation == Isolation.SERIALIZABLE) { // 4628
      // In SERIALIZABLE isolation, an anti-dependency should be detected
      assertThatThrownBy(transaction1::commit).isInstanceOf(CommitConflictException.class); // 4630
    } else { // 4631
      assert isolation == Isolation.READ_COMMITTED || isolation == Isolation.SNAPSHOT; // 4632

      // In READ_COMMITTED or SNAPSHOT isolation

      transaction1.commit(); // 4636

      // The first scan should return the record
      assertThat(result1.size()).isEqualTo(1); // 4639
      assertThat(result1.get(0).getInt(BALANCE)).isEqualTo(1); // 4640

      // The second scan should return the updated record
      assertThat(result2.size()).isEqualTo(1); // 4643
      assertThat(result2.get(0).getInt(BALANCE)).isEqualTo(2); // 4644
    } // 4645
  } // 4646

  @Test
  void scan_RecordUpdatedByAnotherTransaction_WithSerializable_ShouldThrowCommitConflictException() // 4649
      throws TransactionException { // 4650
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(Isolation.SERIALIZABLE); // 4652
    manager.mutate( // 4653
        Arrays.asList( // 4654
            Insert.newBuilder() // 4655
                .namespace(namespace1) // 4656
                .table(TABLE_1) // 4657
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 4658
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 4659
                .intValue(BALANCE, INITIAL_BALANCE) // 4660
                .build(), // 4661
            Insert.newBuilder() // 4662
                .namespace(namespace1) // 4663
                .table(TABLE_1) // 4664
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 4665
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 4666
                .intValue(BALANCE, INITIAL_BALANCE) // 4667
                .build())); // 4668

    // Act Assert
    DistributedTransaction transaction = manager.begin(); // 4671
    List<Result> results = transaction.scan(prepareScan(0, namespace1, TABLE_1)); // 4672

    assertThat(results).hasSize(2); // 4674
    assertThat(results.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 4675
    assertThat(results.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(0); // 4676
    assertThat(results.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 4677
    assertThat(results.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 4678
    assertThat(results.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 4679
    assertThat(results.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 4680

    DistributedTransaction another = manager.begin(); // 4682
    another.update( // 4683
        Update.newBuilder() // 4684
            .namespace(namespace1) // 4685
            .table(TABLE_1) // 4686
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 4687
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 4688
            .intValue(BALANCE, 1) // 4689
            .build()); // 4690
    another.commit(); // 4691

    assertThatThrownBy(transaction::commit).isInstanceOf(CommitConflictException.class); // 4693
  } // 4694

  @Test
  void scan_RecordUpdatedByMyself_WithSerializable_ShouldNotThrowAnyException() // 4697
      throws TransactionException { // 4698
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(Isolation.SERIALIZABLE); // 4700
    manager.mutate( // 4701
        Arrays.asList( // 4702
            Insert.newBuilder() // 4703
                .namespace(namespace1) // 4704
                .table(TABLE_1) // 4705
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 4706
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 4707
                .intValue(BALANCE, INITIAL_BALANCE) // 4708
                .build(), // 4709
            Insert.newBuilder() // 4710
                .namespace(namespace1) // 4711
                .table(TABLE_1) // 4712
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 4713
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 4714
                .intValue(BALANCE, INITIAL_BALANCE) // 4715
                .build())); // 4716

    // Act Assert
    DistributedTransaction transaction = manager.begin(); // 4719
    List<Result> results = transaction.scan(prepareScan(0, namespace1, TABLE_1)); // 4720

    assertThat(results).hasSize(2); // 4722
    assertThat(results.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 4723
    assertThat(results.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(0); // 4724
    assertThat(results.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 4725
    assertThat(results.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 4726
    assertThat(results.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 4727
    assertThat(results.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 4728

    transaction.update( // 4730
        Update.newBuilder() // 4731
            .namespace(namespace1) // 4732
            .table(TABLE_1) // 4733
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 4734
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 4735
            .intValue(BALANCE, 1) // 4736
            .build()); // 4737

    assertThatCode(transaction::commit).doesNotThrowAnyException(); // 4739
  } // 4740

  @Test
  void // 4743
      scan_FirstRecordInsertedByAnotherTransaction_WithSerializable_ShouldThrowCommitConflictException() // 4744
          throws TransactionException { // 4745
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(Isolation.SERIALIZABLE); // 4747
    manager.mutate( // 4748
        Arrays.asList( // 4749
            Insert.newBuilder() // 4750
                .namespace(namespace1) // 4751
                .table(TABLE_1) // 4752
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 4753
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 4754
                .intValue(BALANCE, INITIAL_BALANCE) // 4755
                .build(), // 4756
            Insert.newBuilder() // 4757
                .namespace(namespace1) // 4758
                .table(TABLE_1) // 4759
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 4760
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 2)) // 4761
                .intValue(BALANCE, INITIAL_BALANCE) // 4762
                .build())); // 4763

    // Act Assert
    DistributedTransaction transaction = manager.begin(); // 4766
    List<Result> results = transaction.scan(prepareScan(0, namespace1, TABLE_1)); // 4767

    assertThat(results).hasSize(2); // 4769
    assertThat(results.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 4770
    assertThat(results.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 4771
    assertThat(results.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 4772
    assertThat(results.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 4773
    assertThat(results.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(2); // 4774
    assertThat(results.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 4775

    DistributedTransaction another = manager.begin(); // 4777
    another.insert( // 4778
        Insert.newBuilder() // 4779
            .namespace(namespace1) // 4780
            .table(TABLE_1) // 4781
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 4782
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 4783
            .intValue(BALANCE, INITIAL_BALANCE) // 4784
            .build()); // 4785
    another.commit(); // 4786

    assertThatThrownBy(transaction::commit).isInstanceOf(CommitConflictException.class); // 4788
  } // 4789

  @Test
  void scan_FirstRecordInsertedByMyself_WithSerializable_ShouldNotThrowAnyException() // 4792
      throws TransactionException { // 4793
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(Isolation.SERIALIZABLE); // 4795
    manager.mutate( // 4796
        Arrays.asList( // 4797
            Insert.newBuilder() // 4798
                .namespace(namespace1) // 4799
                .table(TABLE_1) // 4800
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 4801
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 4802
                .intValue(BALANCE, INITIAL_BALANCE) // 4803
                .build(), // 4804
            Insert.newBuilder() // 4805
                .namespace(namespace1) // 4806
                .table(TABLE_1) // 4807
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 4808
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 2)) // 4809
                .intValue(BALANCE, INITIAL_BALANCE) // 4810
                .build())); // 4811

    // Act Assert
    DistributedTransaction transaction = manager.begin(); // 4814
    List<Result> results = transaction.scan(prepareScan(0, namespace1, TABLE_1)); // 4815

    assertThat(results).hasSize(2); // 4817
    assertThat(results.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 4818
    assertThat(results.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 4819
    assertThat(results.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 4820
    assertThat(results.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 4821
    assertThat(results.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(2); // 4822
    assertThat(results.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 4823

    transaction.insert( // 4825
        Insert.newBuilder() // 4826
            .namespace(namespace1) // 4827
            .table(TABLE_1) // 4828
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 4829
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 4830
            .intValue(BALANCE, INITIAL_BALANCE) // 4831
            .build()); // 4832

    assertThatCode(transaction::commit).doesNotThrowAnyException(); // 4834
  } // 4835

  @Test
  void // 4838
      scan_LastRecordInsertedByAnotherTransaction_WithSerializable_ShouldThrowCommitConflictException() // 4839
          throws TransactionException { // 4840
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(Isolation.SERIALIZABLE); // 4842
    manager.mutate( // 4843
        Arrays.asList( // 4844
            Insert.newBuilder() // 4845
                .namespace(namespace1) // 4846
                .table(TABLE_1) // 4847
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 4848
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 4849
                .intValue(BALANCE, INITIAL_BALANCE) // 4850
                .build(), // 4851
            Insert.newBuilder() // 4852
                .namespace(namespace1) // 4853
                .table(TABLE_1) // 4854
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 4855
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 4856
                .intValue(BALANCE, INITIAL_BALANCE) // 4857
                .build())); // 4858

    // Act Assert
    DistributedTransaction transaction = manager.begin(); // 4861
    List<Result> results = transaction.scan(prepareScan(0, namespace1, TABLE_1)); // 4862

    assertThat(results).hasSize(2); // 4864
    assertThat(results.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 4865
    assertThat(results.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(0); // 4866
    assertThat(results.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 4867
    assertThat(results.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 4868
    assertThat(results.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 4869
    assertThat(results.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 4870

    DistributedTransaction another = manager.begin(); // 4872
    another.insert( // 4873
        Insert.newBuilder() // 4874
            .namespace(namespace1) // 4875
            .table(TABLE_1) // 4876
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 4877
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 2)) // 4878
            .intValue(BALANCE, INITIAL_BALANCE) // 4879
            .build()); // 4880
    another.commit(); // 4881

    assertThatThrownBy(transaction::commit).isInstanceOf(CommitConflictException.class); // 4883
  } // 4884

  @Test
  void scan_LastRecordInsertedByMyself_WithSerializable_ShouldNotThrowAnyException() // 4887
      throws TransactionException { // 4888
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(Isolation.SERIALIZABLE); // 4890
    manager.mutate( // 4891
        Arrays.asList( // 4892
            Insert.newBuilder() // 4893
                .namespace(namespace1) // 4894
                .table(TABLE_1) // 4895
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 4896
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 4897
                .intValue(BALANCE, INITIAL_BALANCE) // 4898
                .build(), // 4899
            Insert.newBuilder() // 4900
                .namespace(namespace1) // 4901
                .table(TABLE_1) // 4902
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 4903
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 4904
                .intValue(BALANCE, INITIAL_BALANCE) // 4905
                .build())); // 4906

    // Act Assert
    DistributedTransaction transaction = manager.begin(); // 4909
    List<Result> results = transaction.scan(prepareScan(0, namespace1, TABLE_1)); // 4910

    assertThat(results).hasSize(2); // 4912
    assertThat(results.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 4913
    assertThat(results.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(0); // 4914
    assertThat(results.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 4915
    assertThat(results.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 4916
    assertThat(results.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 4917
    assertThat(results.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 4918

    transaction.insert( // 4920
        Insert.newBuilder() // 4921
            .namespace(namespace1) // 4922
            .table(TABLE_1) // 4923
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 4924
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 2)) // 4925
            .intValue(BALANCE, INITIAL_BALANCE) // 4926
            .build()); // 4927

    assertThatCode(transaction::commit).doesNotThrowAnyException(); // 4929
  } // 4930

  @Test
  void // 4933
      scan_FirstRecordDeletedByAnotherTransaction_WithSerializable_ShouldThrowCommitConflictException() // 4934
          throws TransactionException { // 4935
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(Isolation.SERIALIZABLE); // 4937
    manager.mutate( // 4938
        Arrays.asList( // 4939
            Insert.newBuilder() // 4940
                .namespace(namespace1) // 4941
                .table(TABLE_1) // 4942
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 4943
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 4944
                .intValue(BALANCE, INITIAL_BALANCE) // 4945
                .build(), // 4946
            Insert.newBuilder() // 4947
                .namespace(namespace1) // 4948
                .table(TABLE_1) // 4949
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 4950
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 4951
                .intValue(BALANCE, INITIAL_BALANCE) // 4952
                .build())); // 4953

    // Act Assert
    DistributedTransaction transaction = manager.begin(); // 4956
    List<Result> results = transaction.scan(prepareScan(0, namespace1, TABLE_1)); // 4957

    assertThat(results).hasSize(2); // 4959
    assertThat(results.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 4960
    assertThat(results.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(0); // 4961
    assertThat(results.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 4962
    assertThat(results.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 4963
    assertThat(results.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 4964
    assertThat(results.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 4965

    DistributedTransaction another = manager.begin(); // 4967
    another.delete( // 4968
        Delete.newBuilder() // 4969
            .namespace(namespace1) // 4970
            .table(TABLE_1) // 4971
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 4972
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 4973
            .build()); // 4974
    another.commit(); // 4975

    assertThatThrownBy(transaction::commit).isInstanceOf(CommitConflictException.class); // 4977
  } // 4978

  @Test
  void scan_FirstRecordDeletedByMyself_WithSerializable_ShouldNotThrowAnyException() // 4981
      throws TransactionException { // 4982
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(Isolation.SERIALIZABLE); // 4984
    manager.mutate( // 4985
        Arrays.asList( // 4986
            Insert.newBuilder() // 4987
                .namespace(namespace1) // 4988
                .table(TABLE_1) // 4989
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 4990
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 4991
                .intValue(BALANCE, INITIAL_BALANCE) // 4992
                .build(), // 4993
            Insert.newBuilder() // 4994
                .namespace(namespace1) // 4995
                .table(TABLE_1) // 4996
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 4997
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 4998
                .intValue(BALANCE, INITIAL_BALANCE) // 4999
                .build())); // 5000

    // Act Assert
    DistributedTransaction transaction = manager.begin(); // 5003
    List<Result> results = transaction.scan(prepareScan(0, namespace1, TABLE_1)); // 5004

    assertThat(results).hasSize(2); // 5006
    assertThat(results.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 5007
    assertThat(results.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(0); // 5008
    assertThat(results.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 5009
    assertThat(results.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 5010
    assertThat(results.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 5011
    assertThat(results.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 5012

    transaction.delete( // 5014
        Delete.newBuilder() // 5015
            .namespace(namespace1) // 5016
            .table(TABLE_1) // 5017
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5018
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5019
            .build()); // 5020

    assertThatCode(transaction::commit).doesNotThrowAnyException(); // 5022
  } // 5023

  @Test
  void scan_ScanWithLimitGiven_WithSerializable_ShouldNotThrowAnyException() // 5026
      throws TransactionException { // 5027
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(Isolation.SERIALIZABLE); // 5029
    manager.mutate( // 5030
        Arrays.asList( // 5031
            Insert.newBuilder() // 5032
                .namespace(namespace1) // 5033
                .table(TABLE_1) // 5034
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5035
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5036
                .intValue(BALANCE, INITIAL_BALANCE) // 5037
                .build(), // 5038
            Insert.newBuilder() // 5039
                .namespace(namespace1) // 5040
                .table(TABLE_1) // 5041
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5042
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 5043
                .intValue(BALANCE, INITIAL_BALANCE) // 5044
                .build())); // 5045

    // Act Assert
    DistributedTransaction transaction = manager.begin(); // 5048
    List<Result> results = // 5049
        transaction.scan( // 5050
            Scan.newBuilder() // 5051
                .namespace(namespace1) // 5052
                .table(TABLE_1) // 5053
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5054
                .limit(1) // 5055
                .build()); // 5056

    assertThat(results).hasSize(1); // 5058
    assertThat(results.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 5059
    assertThat(results.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(0); // 5060
    assertThat(results.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 5061

    assertThatCode(transaction::commit).doesNotThrowAnyException(); // 5063
  } // 5064

  @Test
  void // 5067
      scan_ScanWithLimitGiven_RecordInsertedByAnotherTransaction_WithSerializable_ShouldNotThrowAnyException() // 5068
          throws TransactionException { // 5069
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(Isolation.SERIALIZABLE); // 5071
    manager.mutate( // 5072
        Arrays.asList( // 5073
            Insert.newBuilder() // 5074
                .namespace(namespace1) // 5075
                .table(TABLE_1) // 5076
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5077
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5078
                .intValue(BALANCE, INITIAL_BALANCE) // 5079
                .build(), // 5080
            Insert.newBuilder() // 5081
                .namespace(namespace1) // 5082
                .table(TABLE_1) // 5083
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5084
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 5085
                .intValue(BALANCE, INITIAL_BALANCE) // 5086
                .build())); // 5087

    // Act Assert
    DistributedTransaction transaction = manager.begin(); // 5090
    List<Result> results = // 5091
        transaction.scan( // 5092
            Scan.newBuilder() // 5093
                .namespace(namespace1) // 5094
                .table(TABLE_1) // 5095
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5096
                .limit(2) // 5097
                .build()); // 5098

    assertThat(results).hasSize(2); // 5100
    assertThat(results.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 5101
    assertThat(results.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(0); // 5102
    assertThat(results.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 5103
    assertThat(results.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 5104
    assertThat(results.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 5105
    assertThat(results.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 5106

    DistributedTransaction another = manager.begin(); // 5108
    another.insert( // 5109
        Insert.newBuilder() // 5110
            .namespace(namespace1) // 5111
            .table(TABLE_1) // 5112
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5113
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 2)) // 5114
            .intValue(BALANCE, INITIAL_BALANCE) // 5115
            .build()); // 5116
    another.commit(); // 5117

    assertThatCode(transaction::commit).doesNotThrowAnyException(); // 5119
  } // 5120

  @Test
  void // 5123
      scan_ScanWithLimitGiven_FirstRecordInsertedByAnotherTransaction_WithSerializable_ShouldThrowCommitConflictException() // 5124
          throws TransactionException { // 5125
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(Isolation.SERIALIZABLE); // 5127
    manager.mutate( // 5128
        Arrays.asList( // 5129
            Insert.newBuilder() // 5130
                .namespace(namespace1) // 5131
                .table(TABLE_1) // 5132
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5133
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 5134
                .intValue(BALANCE, INITIAL_BALANCE) // 5135
                .build(), // 5136
            Insert.newBuilder() // 5137
                .namespace(namespace1) // 5138
                .table(TABLE_1) // 5139
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5140
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 2)) // 5141
                .intValue(BALANCE, INITIAL_BALANCE) // 5142
                .build())); // 5143

    // Act Assert
    DistributedTransaction transaction = manager.begin(); // 5146
    List<Result> results = // 5147
        transaction.scan( // 5148
            Scan.newBuilder() // 5149
                .namespace(namespace1) // 5150
                .table(TABLE_1) // 5151
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5152
                .limit(2) // 5153
                .build()); // 5154

    assertThat(results).hasSize(2); // 5156
    assertThat(results.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 5157
    assertThat(results.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 5158
    assertThat(results.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 5159
    assertThat(results.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 5160
    assertThat(results.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(2); // 5161
    assertThat(results.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 5162

    DistributedTransaction another = manager.begin(); // 5164
    another.insert( // 5165
        Insert.newBuilder() // 5166
            .namespace(namespace1) // 5167
            .table(TABLE_1) // 5168
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5169
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5170
            .intValue(BALANCE, INITIAL_BALANCE) // 5171
            .build()); // 5172
    another.commit(); // 5173

    assertThatThrownBy(transaction::commit).isInstanceOf(CommitConflictException.class); // 5175
  } // 5176

  @Test
  void // 5179
      scan_ScanWithLimitGiven_FirstRecordInsertedByMyself_WithSerializable_ShouldNotThrowAnyException() // 5180
          throws TransactionException { // 5181
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(Isolation.SERIALIZABLE); // 5183
    manager.mutate( // 5184
        Arrays.asList( // 5185
            Insert.newBuilder() // 5186
                .namespace(namespace1) // 5187
                .table(TABLE_1) // 5188
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5189
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 5190
                .intValue(BALANCE, INITIAL_BALANCE) // 5191
                .build(), // 5192
            Insert.newBuilder() // 5193
                .namespace(namespace1) // 5194
                .table(TABLE_1) // 5195
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5196
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 2)) // 5197
                .intValue(BALANCE, INITIAL_BALANCE) // 5198
                .build())); // 5199

    // Act Assert
    DistributedTransaction transaction = manager.begin(); // 5202
    List<Result> results = // 5203
        transaction.scan( // 5204
            Scan.newBuilder() // 5205
                .namespace(namespace1) // 5206
                .table(TABLE_1) // 5207
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5208
                .limit(2) // 5209
                .build()); // 5210

    assertThat(results.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 5212
    assertThat(results.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 5213
    assertThat(results.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 5214
    assertThat(results.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 5215
    assertThat(results.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(2); // 5216
    assertThat(results.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 5217

    transaction.insert( // 5219
        Insert.newBuilder() // 5220
            .namespace(namespace1) // 5221
            .table(TABLE_1) // 5222
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5223
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5224
            .intValue(BALANCE, INITIAL_BALANCE) // 5225
            .build()); // 5226

    assertThatCode(transaction::commit).doesNotThrowAnyException(); // 5228
  } // 5229

  @Test
  void // 5232
      scan_ScanWithLimitGiven_LastRecordInsertedByAnotherTransaction_WithSerializable_ShouldThrowCommitConflictException() // 5233
          throws TransactionException { // 5234
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(Isolation.SERIALIZABLE); // 5236
    manager.mutate( // 5237
        Arrays.asList( // 5238
            Insert.newBuilder() // 5239
                .namespace(namespace1) // 5240
                .table(TABLE_1) // 5241
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5242
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5243
                .intValue(BALANCE, INITIAL_BALANCE) // 5244
                .build(), // 5245
            Insert.newBuilder() // 5246
                .namespace(namespace1) // 5247
                .table(TABLE_1) // 5248
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5249
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 5250
                .intValue(BALANCE, INITIAL_BALANCE) // 5251
                .build())); // 5252

    // Act Assert
    DistributedTransaction transaction = manager.begin(); // 5255
    List<Result> results = // 5256
        transaction.scan( // 5257
            Scan.newBuilder() // 5258
                .namespace(namespace1) // 5259
                .table(TABLE_1) // 5260
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5261
                .limit(3) // 5262
                .build()); // 5263

    assertThat(results.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 5265
    assertThat(results.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(0); // 5266
    assertThat(results.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 5267
    assertThat(results.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 5268
    assertThat(results.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 5269
    assertThat(results.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 5270

    DistributedTransaction another = manager.begin(); // 5272
    another.insert( // 5273
        Insert.newBuilder() // 5274
            .namespace(namespace1) // 5275
            .table(TABLE_1) // 5276
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5277
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 2)) // 5278
            .intValue(BALANCE, INITIAL_BALANCE) // 5279
            .build()); // 5280
    another.commit(); // 5281

    assertThatThrownBy(transaction::commit).isInstanceOf(CommitConflictException.class); // 5283
  } // 5284

  @Test
  void // 5287
      scan_ScanWithLimitGiven_LastRecordInsertedByMyself_WithSerializable_ShouldNotThrowAnyException() // 5288
          throws TransactionException { // 5289
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(Isolation.SERIALIZABLE); // 5291
    manager.mutate( // 5292
        Arrays.asList( // 5293
            Insert.newBuilder() // 5294
                .namespace(namespace1) // 5295
                .table(TABLE_1) // 5296
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5297
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5298
                .intValue(BALANCE, INITIAL_BALANCE) // 5299
                .build(), // 5300
            Insert.newBuilder() // 5301
                .namespace(namespace1) // 5302
                .table(TABLE_1) // 5303
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5304
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 5305
                .intValue(BALANCE, INITIAL_BALANCE) // 5306
                .build())); // 5307

    // Act Assert
    DistributedTransaction transaction = manager.begin(); // 5310
    List<Result> results = // 5311
        transaction.scan( // 5312
            Scan.newBuilder() // 5313
                .namespace(namespace1) // 5314
                .table(TABLE_1) // 5315
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5316
                .limit(3) // 5317
                .build()); // 5318

    assertThat(results.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 5320
    assertThat(results.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(0); // 5321
    assertThat(results.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 5322
    assertThat(results.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 5323
    assertThat(results.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 5324
    assertThat(results.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 5325

    transaction.insert( // 5327
        Insert.newBuilder() // 5328
            .namespace(namespace1) // 5329
            .table(TABLE_1) // 5330
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5331
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 2)) // 5332
            .intValue(BALANCE, INITIAL_BALANCE) // 5333
            .build()); // 5334

    assertThatCode(transaction::commit).doesNotThrowAnyException(); // 5336
  } // 5337

  @Test
  void scan_ScanAllGiven_WithSerializable_ShouldNotThrowAnyException() throws TransactionException { // 5340
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(Isolation.SERIALIZABLE); // 5342
    manager.mutate( // 5343
        Arrays.asList( // 5344
            Insert.newBuilder() // 5345
                .namespace(namespace1) // 5346
                .table(TABLE_1) // 5347
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5348
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5349
                .intValue(BALANCE, INITIAL_BALANCE) // 5350
                .build(), // 5351
            Insert.newBuilder() // 5352
                .namespace(namespace1) // 5353
                .table(TABLE_1) // 5354
                .partitionKey(Key.ofInt(ACCOUNT_ID, 1)) // 5355
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5356
                .intValue(BALANCE, INITIAL_BALANCE) // 5357
                .build(), // 5358
            Insert.newBuilder() // 5359
                .namespace(namespace1) // 5360
                .table(TABLE_1) // 5361
                .partitionKey(Key.ofInt(ACCOUNT_ID, 2)) // 5362
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5363
                .intValue(BALANCE, INITIAL_BALANCE) // 5364
                .build(), // 5365
            Insert.newBuilder() // 5366
                .namespace(namespace1) // 5367
                .table(TABLE_1) // 5368
                .partitionKey(Key.ofInt(ACCOUNT_ID, 3)) // 5369
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5370
                .intValue(BALANCE, INITIAL_BALANCE) // 5371
                .build(), // 5372
            Insert.newBuilder() // 5373
                .namespace(namespace1) // 5374
                .table(TABLE_1) // 5375
                .partitionKey(Key.ofInt(ACCOUNT_ID, 4)) // 5376
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5377
                .intValue(BALANCE, INITIAL_BALANCE) // 5378
                .build())); // 5379

    // Act Assert
    DistributedTransaction transaction = manager.begin(); // 5382
    List<Result> results = // 5383
        transaction.scan(Scan.newBuilder().namespace(namespace1).table(TABLE_1).all().build()); // 5384

    assertThat(results).hasSize(5); // 5386

    Set<Integer> expectedIds = Sets.newHashSet(0, 1, 2, 3, 4); // 5388
    for (Result result : results) { // 5389
      expectedIds.remove(result.getInt(ACCOUNT_ID)); // 5390
      assertThat(result.getInt(ACCOUNT_TYPE)).isEqualTo(0); // 5391
      assertThat(result.getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 5392
    } // 5393
    assertThat(expectedIds).isEmpty(); // 5394

    assertThatCode(transaction::commit).doesNotThrowAnyException(); // 5396
  } // 5397

  @Test
  void scan_ScanAllWithLimitGiven_WithSerializable_ShouldNotThrowAnyException() // 5400
      throws TransactionException { // 5401
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(Isolation.SERIALIZABLE); // 5403
    manager.mutate( // 5404
        Arrays.asList( // 5405
            Insert.newBuilder() // 5406
                .namespace(namespace1) // 5407
                .table(TABLE_1) // 5408
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5409
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5410
                .intValue(BALANCE, INITIAL_BALANCE) // 5411
                .build(), // 5412
            Insert.newBuilder() // 5413
                .namespace(namespace1) // 5414
                .table(TABLE_1) // 5415
                .partitionKey(Key.ofInt(ACCOUNT_ID, 1)) // 5416
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5417
                .intValue(BALANCE, INITIAL_BALANCE) // 5418
                .build(), // 5419
            Insert.newBuilder() // 5420
                .namespace(namespace1) // 5421
                .table(TABLE_1) // 5422
                .partitionKey(Key.ofInt(ACCOUNT_ID, 2)) // 5423
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5424
                .intValue(BALANCE, INITIAL_BALANCE) // 5425
                .build(), // 5426
            Insert.newBuilder() // 5427
                .namespace(namespace1) // 5428
                .table(TABLE_1) // 5429
                .partitionKey(Key.ofInt(ACCOUNT_ID, 3)) // 5430
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5431
                .intValue(BALANCE, INITIAL_BALANCE) // 5432
                .build(), // 5433
            Insert.newBuilder() // 5434
                .namespace(namespace1) // 5435
                .table(TABLE_1) // 5436
                .partitionKey(Key.ofInt(ACCOUNT_ID, 4)) // 5437
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5438
                .intValue(BALANCE, INITIAL_BALANCE) // 5439
                .build())); // 5440

    // Act Assert
    DistributedTransaction transaction = manager.begin(); // 5443
    List<Result> results = // 5444
        transaction.scan( // 5445
            Scan.newBuilder().namespace(namespace1).table(TABLE_1).all().limit(3).build()); // 5446

    assertThat(results).hasSize(3); // 5448

    Set<Integer> expectedIds = Sets.newHashSet(0, 1, 2, 3, 4); // 5450
    for (Result result : results) { // 5451
      expectedIds.remove(result.getInt(ACCOUNT_ID)); // 5452
      assertThat(result.getInt(ACCOUNT_TYPE)).isEqualTo(0); // 5453
      assertThat(result.getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 5454
    } // 5455
    assertThat(expectedIds).hasSize(2); // 5456

    assertThatCode(transaction::commit).doesNotThrowAnyException(); // 5458
  } // 5459

  @Test
  public void scan_ScanWithIndexGiven_WithSerializable_ShouldThrowIllegalArgumentException() // 5462
      throws TransactionException { // 5463
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(Isolation.SERIALIZABLE); // 5465
    manager.mutate( // 5466
        Arrays.asList( // 5467
            Insert.newBuilder() // 5468
                .namespace(namespace1) // 5469
                .table(TABLE_1) // 5470
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5471
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5472
                .intValue(BALANCE, INITIAL_BALANCE) // 5473
                .build(), // 5474
            Insert.newBuilder() // 5475
                .namespace(namespace1) // 5476
                .table(TABLE_1) // 5477
                .partitionKey(Key.ofInt(ACCOUNT_ID, 1)) // 5478
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5479
                .intValue(BALANCE, INITIAL_BALANCE) // 5480
                .build(), // 5481
            Insert.newBuilder() // 5482
                .namespace(namespace1) // 5483
                .table(TABLE_1) // 5484
                .partitionKey(Key.ofInt(ACCOUNT_ID, 2)) // 5485
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5486
                .intValue(BALANCE, INITIAL_BALANCE) // 5487
                .build(), // 5488
            Insert.newBuilder() // 5489
                .namespace(namespace1) // 5490
                .table(TABLE_1) // 5491
                .partitionKey(Key.ofInt(ACCOUNT_ID, 3)) // 5492
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5493
                .intValue(BALANCE, INITIAL_BALANCE) // 5494
                .build(), // 5495
            Insert.newBuilder() // 5496
                .namespace(namespace1) // 5497
                .table(TABLE_1) // 5498
                .partitionKey(Key.ofInt(ACCOUNT_ID, 4)) // 5499
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5500
                .intValue(BALANCE, INITIAL_BALANCE) // 5501
                .build())); // 5502

    // Act Assert
    DistributedTransaction transaction = manager.begin(); // 5505
    // Index scans are not allowed in SERIALIZABLE isolation
    assertThatThrownBy( // 5507
            () -> // 5508
                transaction.scan( // 5509
                    Scan.newBuilder() // 5510
                        .namespace(namespace1) // 5511
                        .table(TABLE_1) // 5512
                        .indexKey(Key.ofInt(BALANCE, INITIAL_BALANCE)) // 5513
                        .build())) // 5514
        .isInstanceOf(IllegalArgumentException.class); // 5515
  } // 5516

  @Test
  public void get_GetWithIndexGiven_WithSerializable_ShouldThrowIllegalArgumentException() // 5519
      throws TransactionException { // 5520
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(Isolation.SERIALIZABLE); // 5522
    manager.insert( // 5523
        Insert.newBuilder() // 5524
            .namespace(namespace1) // 5525
            .table(TABLE_1) // 5526
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5527
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5528
            .intValue(BALANCE, INITIAL_BALANCE) // 5529
            .build()); // 5530

    // Act Assert
    DistributedTransaction transaction = manager.begin(); // 5533

    // Index gets are not allowed in SERIALIZABLE isolation
    assertThatThrownBy( // 5536
            () -> // 5537
                transaction.get( // 5538
                    Get.newBuilder() // 5539
                        .namespace(namespace1) // 5540
                        .table(TABLE_1) // 5541
                        .indexKey(Key.ofInt(BALANCE, INITIAL_BALANCE)) // 5542
                        .build())) // 5543
        .isInstanceOf(IllegalArgumentException.class); // 5544
  } // 5545

  @Test
  void getScanner_WithSerializable_ShouldNotThrowAnyException() throws TransactionException { // 5548
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(Isolation.SERIALIZABLE); // 5550
    manager.mutate( // 5551
        Arrays.asList( // 5552
            Insert.newBuilder() // 5553
                .namespace(namespace1) // 5554
                .table(TABLE_1) // 5555
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5556
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5557
                .intValue(BALANCE, INITIAL_BALANCE) // 5558
                .build(), // 5559
            Insert.newBuilder() // 5560
                .namespace(namespace1) // 5561
                .table(TABLE_1) // 5562
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5563
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 5564
                .intValue(BALANCE, INITIAL_BALANCE) // 5565
                .build(), // 5566
            Insert.newBuilder() // 5567
                .namespace(namespace1) // 5568
                .table(TABLE_1) // 5569
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5570
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 2)) // 5571
                .intValue(BALANCE, INITIAL_BALANCE) // 5572
                .build())); // 5573

    Scan scan = prepareScan(0, namespace1, TABLE_1); // 5575
    DistributedTransaction transaction = manager.begin(); // 5576

    // Act Assert
    TransactionCrudOperable.Scanner scanner = transaction.getScanner(scan); // 5579
    Optional<Result> result1 = scanner.one(); // 5580
    assertThat(result1).isNotEmpty(); // 5581
    assertThat(result1.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 5582
    assertThat(result1.get().getInt(ACCOUNT_TYPE)).isEqualTo(0); // 5583
    assertThat(result1.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 5584

    Optional<Result> result2 = scanner.one(); // 5586
    assertThat(result2).isNotEmpty(); // 5587
    assertThat(result2.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 5588
    assertThat(result2.get().getInt(ACCOUNT_TYPE)).isEqualTo(1); // 5589
    assertThat(result2.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 5590

    scanner.close(); // 5592

    assertThatCode(transaction::commit).doesNotThrowAnyException(); // 5594
  } // 5595

  @Test
  void // 5598
      getScanner_FirstInsertedRecordByAnotherTransaction_WithSerializable_ShouldNotThrowCommitConflictException() // 5599
          throws TransactionException { // 5600
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(Isolation.SERIALIZABLE); // 5602
    manager.mutate( // 5603
        Arrays.asList( // 5604
            Insert.newBuilder() // 5605
                .namespace(namespace1) // 5606
                .table(TABLE_1) // 5607
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5608
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 5609
                .intValue(BALANCE, INITIAL_BALANCE) // 5610
                .build(), // 5611
            Insert.newBuilder() // 5612
                .namespace(namespace1) // 5613
                .table(TABLE_1) // 5614
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5615
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 2)) // 5616
                .intValue(BALANCE, INITIAL_BALANCE) // 5617
                .build())); // 5618

    Scan scan = prepareScan(0, namespace1, TABLE_1); // 5620
    DistributedTransaction transaction = manager.begin(); // 5621

    // Act Assert
    TransactionCrudOperable.Scanner scanner = transaction.getScanner(scan); // 5624
    Optional<Result> result1 = scanner.one(); // 5625
    assertThat(result1).isNotEmpty(); // 5626
    assertThat(result1.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 5627
    assertThat(result1.get().getInt(ACCOUNT_TYPE)).isEqualTo(1); // 5628
    assertThat(result1.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 5629

    Optional<Result> result2 = scanner.one(); // 5631
    assertThat(result2).isNotEmpty(); // 5632
    assertThat(result2.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 5633
    assertThat(result2.get().getInt(ACCOUNT_TYPE)).isEqualTo(2); // 5634
    assertThat(result2.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 5635

    scanner.close(); // 5637

    DistributedTransaction another = manager.begin(); // 5639
    another.insert( // 5640
        Insert.newBuilder() // 5641
            .namespace(namespace1) // 5642
            .table(TABLE_1) // 5643
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5644
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5645
            .intValue(BALANCE, INITIAL_BALANCE) // 5646
            .build()); // 5647
    another.commit(); // 5648

    assertThatThrownBy(transaction::commit).isInstanceOf(CommitConflictException.class); // 5650
  } // 5651

  @Test
  void getScanner_RecordInsertedByAnotherTransaction_WithSerializable_ShouldNotThrowAnyException() // 5654
      throws TransactionException { // 5655
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(Isolation.SERIALIZABLE); // 5657
    manager.mutate( // 5658
        Arrays.asList( // 5659
            Insert.newBuilder() // 5660
                .namespace(namespace1) // 5661
                .table(TABLE_1) // 5662
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5663
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5664
                .intValue(BALANCE, INITIAL_BALANCE) // 5665
                .build(), // 5666
            Insert.newBuilder() // 5667
                .namespace(namespace1) // 5668
                .table(TABLE_1) // 5669
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5670
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 5671
                .intValue(BALANCE, INITIAL_BALANCE) // 5672
                .build())); // 5673

    Scan scan = prepareScan(0, namespace1, TABLE_1); // 5675
    DistributedTransaction transaction = manager.begin(); // 5676

    // Act Assert
    TransactionCrudOperable.Scanner scanner = transaction.getScanner(scan); // 5679
    Optional<Result> result1 = scanner.one(); // 5680
    assertThat(result1).isNotEmpty(); // 5681
    assertThat(result1.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 5682
    assertThat(result1.get().getInt(ACCOUNT_TYPE)).isEqualTo(0); // 5683
    assertThat(result1.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 5684

    Optional<Result> result2 = scanner.one(); // 5686
    assertThat(result2).isNotEmpty(); // 5687
    assertThat(result2.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 5688
    assertThat(result2.get().getInt(ACCOUNT_TYPE)).isEqualTo(1); // 5689
    assertThat(result2.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 5690

    scanner.close(); // 5692

    DistributedTransaction another = manager.begin(); // 5694
    another.insert( // 5695
        Insert.newBuilder() // 5696
            .namespace(namespace1) // 5697
            .table(TABLE_1) // 5698
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5699
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 2)) // 5700
            .intValue(BALANCE, INITIAL_BALANCE) // 5701
            .build()); // 5702
    another.commit(); // 5703

    assertThatCode(transaction::commit).doesNotThrowAnyException(); // 5705
  } // 5706

  @Test
  void // 5709
      getScanner_RecordUpdatedByAnotherTransaction_WithSerializable_ShouldThrowCommitConflictException() // 5710
          throws TransactionException { // 5711
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(Isolation.SERIALIZABLE); // 5713
    manager.mutate( // 5714
        Arrays.asList( // 5715
            Insert.newBuilder() // 5716
                .namespace(namespace1) // 5717
                .table(TABLE_1) // 5718
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5719
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5720
                .intValue(BALANCE, INITIAL_BALANCE) // 5721
                .build(), // 5722
            Insert.newBuilder() // 5723
                .namespace(namespace1) // 5724
                .table(TABLE_1) // 5725
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5726
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 5727
                .intValue(BALANCE, INITIAL_BALANCE) // 5728
                .build())); // 5729

    Scan scan = prepareScan(0, namespace1, TABLE_1); // 5731
    DistributedTransaction transaction = manager.begin(); // 5732

    // Act Assert
    TransactionCrudOperable.Scanner scanner = transaction.getScanner(scan); // 5735
    Optional<Result> result1 = scanner.one(); // 5736
    assertThat(result1).isNotEmpty(); // 5737
    assertThat(result1.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 5738
    assertThat(result1.get().getInt(ACCOUNT_TYPE)).isEqualTo(0); // 5739
    assertThat(result1.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 5740

    Optional<Result> result2 = scanner.one(); // 5742
    assertThat(result2).isNotEmpty(); // 5743
    assertThat(result2.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 5744
    assertThat(result2.get().getInt(ACCOUNT_TYPE)).isEqualTo(1); // 5745
    assertThat(result2.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 5746

    scanner.close(); // 5748

    DistributedTransaction another = manager.begin(); // 5750
    another.update( // 5751
        Update.newBuilder() // 5752
            .namespace(namespace1) // 5753
            .table(TABLE_1) // 5754
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5755
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5756
            .intValue(BALANCE, 0) // 5757
            .build()); // 5758
    another.commit(); // 5759

    assertThatThrownBy(transaction::commit).isInstanceOf(CommitConflictException.class); // 5761
  } // 5762

  @ParameterizedTest
  @EnumSource(value = Isolation.class, mode = EnumSource.Mode.EXCLUDE, names = "SERIALIZABLE") // 5765
  public void getAndUpdate_GetWithIndexGiven_ShouldUpdate(Isolation isolation) // 5766
      throws TransactionException { // 5767
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 5769
    manager.insert( // 5770
        Insert.newBuilder() // 5771
            .namespace(namespace1) // 5772
            .table(TABLE_1) // 5773
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5774
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5775
            .intValue(BALANCE, INITIAL_BALANCE) // 5776
            .build()); // 5777

    // Act Assert
    DistributedTransaction transaction = manager.begin(); // 5780
    Optional<Result> result = // 5781
        transaction.get( // 5782
            Get.newBuilder() // 5783
                .namespace(namespace1) // 5784
                .table(TABLE_1) // 5785
                .indexKey(Key.ofInt(BALANCE, INITIAL_BALANCE)) // 5786
                .build()); // 5787

    assertThat(result).isPresent(); // 5789
    assertThat(result.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 5790
    assertThat(result.get().getInt(ACCOUNT_TYPE)).isEqualTo(0); // 5791
    assertThat(result.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 5792

    transaction.update( // 5794
        Update.newBuilder() // 5795
            .namespace(namespace1) // 5796
            .table(TABLE_1) // 5797
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5798
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5799
            .intValue(BALANCE, 1) // 5800
            .build()); // 5801

    transaction.commit(); // 5803

    Optional<Result> actual = // 5805
        manager.get( // 5806
            Get.newBuilder() // 5807
                .namespace(namespace1) // 5808
                .table(TABLE_1) // 5809
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5810
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5811
                .build()); // 5812
    assertThat(actual).isPresent(); // 5813
    assertThat(actual.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 5814
    assertThat(actual.get().getInt(ACCOUNT_TYPE)).isEqualTo(0); // 5815
    assertThat(actual.get().getInt(BALANCE)).isEqualTo(1); // 5816
  } // 5817

  @ParameterizedTest
  @EnumSource(value = Isolation.class, mode = EnumSource.Mode.EXCLUDE, names = "SERIALIZABLE") // 5820
  public void scanAndUpdate_ScanWithIndexGiven_ShouldUpdate(Isolation isolation) // 5821
      throws TransactionException { // 5822
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 5824
    manager.mutate( // 5825
        Arrays.asList( // 5826
            Insert.newBuilder() // 5827
                .namespace(namespace1) // 5828
                .table(TABLE_1) // 5829
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5830
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5831
                .intValue(BALANCE, INITIAL_BALANCE) // 5832
                .build(), // 5833
            Insert.newBuilder() // 5834
                .namespace(namespace1) // 5835
                .table(TABLE_1) // 5836
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5837
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 5838
                .intValue(BALANCE, INITIAL_BALANCE) // 5839
                .build(), // 5840
            Insert.newBuilder() // 5841
                .namespace(namespace1) // 5842
                .table(TABLE_1) // 5843
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5844
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 2)) // 5845
                .intValue(BALANCE, INITIAL_BALANCE) // 5846
                .build())); // 5847

    // Act Assert
    DistributedTransaction transaction = manager.begin(); // 5850
    List<Result> results = // 5851
        transaction.scan( // 5852
            Scan.newBuilder() // 5853
                .namespace(namespace1) // 5854
                .table(TABLE_1) // 5855
                .indexKey(Key.ofInt(BALANCE, INITIAL_BALANCE)) // 5856
                .build()); // 5857

    assertThat(results).hasSize(3); // 5859
    Set<Integer> expectedTypes = Sets.newHashSet(0, 1, 2); // 5860
    for (Result result : results) { // 5861
      assertThat(result.getInt(ACCOUNT_ID)).isEqualTo(0); // 5862
      expectedTypes.remove(result.getInt(ACCOUNT_TYPE)); // 5863
      assertThat(result.getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 5864
    } // 5865
    assertThat(expectedTypes).isEmpty(); // 5866

    transaction.update( // 5868
        Update.newBuilder() // 5869
            .namespace(namespace1) // 5870
            .table(TABLE_1) // 5871
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5872
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5873
            .intValue(BALANCE, 1) // 5874
            .build()); // 5875
    transaction.update( // 5876
        Update.newBuilder() // 5877
            .namespace(namespace1) // 5878
            .table(TABLE_1) // 5879
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5880
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 2)) // 5881
            .intValue(BALANCE, 2) // 5882
            .build()); // 5883

    transaction.commit(); // 5885

    transaction = manager.beginReadOnly(); // 5887
    Optional<Result> actual1 = // 5888
        transaction.get( // 5889
            Get.newBuilder() // 5890
                .namespace(namespace1) // 5891
                .table(TABLE_1) // 5892
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5893
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5894
                .build()); // 5895
    Optional<Result> actual2 = // 5896
        transaction.get( // 5897
            Get.newBuilder() // 5898
                .namespace(namespace1) // 5899
                .table(TABLE_1) // 5900
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5901
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 5902
                .build()); // 5903
    Optional<Result> actual3 = // 5904
        transaction.get( // 5905
            Get.newBuilder() // 5906
                .namespace(namespace1) // 5907
                .table(TABLE_1) // 5908
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5909
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 2)) // 5910
                .build()); // 5911
    transaction.commit(); // 5912

    assertThat(actual1).isPresent(); // 5914
    assertThat(actual1.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 5915
    assertThat(actual1.get().getInt(ACCOUNT_TYPE)).isEqualTo(0); // 5916
    assertThat(actual1.get().getInt(BALANCE)).isEqualTo(1); // 5917

    assertThat(actual2).isPresent(); // 5919
    assertThat(actual2.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 5920
    assertThat(actual2.get().getInt(ACCOUNT_TYPE)).isEqualTo(1); // 5921
    assertThat(actual2.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 5922

    assertThat(actual3).isPresent(); // 5924
    assertThat(actual3.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 5925
    assertThat(actual3.get().getInt(ACCOUNT_TYPE)).isEqualTo(2); // 5926
    assertThat(actual3.get().getInt(BALANCE)).isEqualTo(2); // 5927
  } // 5928

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyMode") // 5931
  void // 5932
      get_WithConjunction_ForPreparedRecordWhoseBeforeImageMatchesConjunction_ShouldReturnRecordAfterLazyRecovery( // 5933
          Isolation isolation, boolean readOnly) // 5934
          throws UnknownTransactionStatusException, CrudException, ExecutionException, // 5935
              CommitException { // 5936
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 5938
    manager.insert( // 5939
        Insert.newBuilder() // 5940
            .namespace(namespace1) // 5941
            .table(TABLE_1) // 5942
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5943
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5944
            .intValue(BALANCE, INITIAL_BALANCE) // 5945
            .build()); // 5946

    // Create a prepared record without before image
    Put put = // 5949
        Put.newBuilder() // 5950
            .namespace(namespace1) // 5951
            .table(TABLE_1) // 5952
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5953
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5954
            .intValue(BALANCE, 100) // 5955
            .build(); // 5956
    Optional<Result> result = // 5957
        originalStorage.get( // 5958
            Get.newBuilder() // 5959
                .namespace(namespace1) // 5960
                .table(TABLE_1) // 5961
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5962
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5963
                .build()); // 5964
    String transactionId = UUID.randomUUID().toString(); // 5965
    PrepareMutationComposer prepareMutationComposer = // 5966
        new PrepareMutationComposer( // 5967
            transactionId, // 5968
            System.currentTimeMillis() - (RecoveryHandler.TRANSACTION_LIFETIME_MILLIS + 1), // 5969
            new TransactionTableMetadataManager(admin, 0)); // 5970
    prepareMutationComposer.add(put, result.map(TransactionResult::new).orElse(null)); // 5971
    originalStorage.mutate(prepareMutationComposer.get()); // 5972

    // Act Assert
    DistributedTransaction transaction = begin(manager, readOnly); // 5975
    Optional<Result> actual = // 5976
        transaction.get( // 5977
            Get.newBuilder() // 5978
                .namespace(namespace1) // 5979
                .table(TABLE_1) // 5980
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 5981
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 5982
                .where(column(BALANCE).isEqualToInt(INITIAL_BALANCE)) // 5983
                .build()); // 5984
    transaction.commit(); // 5985

    assertThat(actual).isPresent(); // 5987
    assertThat(actual.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 5988
    assertThat(actual.get().getInt(ACCOUNT_TYPE)).isEqualTo(0); // 5989
    assertThat(actual.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 5990
  } // 5991

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyMode") // 5994
  void // 5995
      get_WithConjunction_ForCommittedRecordWhoseBeforeImageMatchesConjunction_ShouldNotReturnRecord( // 5996
          Isolation isolation, boolean readOnly) // 5997
          throws UnknownTransactionStatusException, CrudException, ExecutionException, // 5998
              CommitException { // 5999
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 6001
    manager.insert( // 6002
        Insert.newBuilder() // 6003
            .namespace(namespace1) // 6004
            .table(TABLE_1) // 6005
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6006
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6007
            .intValue(BALANCE, INITIAL_BALANCE) // 6008
            .build()); // 6009

    // Create a committed record with before image to simulate an old committed record that has both
    // after and before images
    Put put = // 6013
        Put.newBuilder() // 6014
            .namespace(namespace1) // 6015
            .table(TABLE_1) // 6016
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6017
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6018
            .intValue(BALANCE, 100) // 6019
            .build(); // 6020
    Optional<Result> result = // 6021
        originalStorage.get( // 6022
            Get.newBuilder() // 6023
                .namespace(namespace1) // 6024
                .table(TABLE_1) // 6025
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6026
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6027
                .build()); // 6028
    String transactionId = UUID.randomUUID().toString(); // 6029
    PrepareMutationComposer prepareMutationComposer = // 6030
        new PrepareMutationComposer( // 6031
            transactionId, // 6032
            System.currentTimeMillis() - (RecoveryHandler.TRANSACTION_LIFETIME_MILLIS + 1), // 6033
            new TransactionTableMetadataManager(admin, 0)); // 6034
    prepareMutationComposer.add(put, result.map(TransactionResult::new).orElse(null)); // 6035
    originalStorage.mutate(prepareMutationComposer.get()); // 6036
    originalStorage.put( // 6037
        Put.newBuilder() // 6038
            .namespace(namespace1) // 6039
            .table(TABLE_1) // 6040
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6041
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6042
            .intValue(Attribute.STATE, TransactionState.COMMITTED.get()) // 6043
            .bigIntValue(Attribute.COMMITTED_AT, System.currentTimeMillis()) // 6044
            .build()); // 6045

    // Act Assert
    DistributedTransaction transaction = begin(manager, readOnly); // 6048
    Optional<Result> actual = // 6049
        transaction.get( // 6050
            Get.newBuilder() // 6051
                .namespace(namespace1) // 6052
                .table(TABLE_1) // 6053
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6054
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6055
                .where(column(BALANCE).isEqualToInt(INITIAL_BALANCE)) // 6056
                .build()); // 6057
    transaction.commit(); // 6058

    assertThat(actual).isNotPresent(); // 6060
  } // 6061

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyMode") // 6064
  void // 6065
      scan_WithConjunction_ForPreparedRecordWhoseBeforeImageMatchesConjunction_ShouldReturnRecordAfterLazyRecovery( // 6066
          Isolation isolation, boolean readOnly) // 6067
          throws UnknownTransactionStatusException, CrudException, ExecutionException, // 6068
              CommitException { // 6069
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 6071
    manager.mutate( // 6072
        Arrays.asList( // 6073
            Insert.newBuilder() // 6074
                .namespace(namespace1) // 6075
                .table(TABLE_1) // 6076
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6077
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6078
                .intValue(BALANCE, INITIAL_BALANCE) // 6079
                .build(), // 6080
            Insert.newBuilder() // 6081
                .namespace(namespace1) // 6082
                .table(TABLE_1) // 6083
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6084
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 6085
                .intValue(BALANCE, INITIAL_BALANCE) // 6086
                .build())); // 6087

    // Create a prepared record without before image
    Optional<Result> result = // 6090
        originalStorage.get( // 6091
            Get.newBuilder() // 6092
                .namespace(namespace1) // 6093
                .table(TABLE_1) // 6094
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6095
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6096
                .build()); // 6097
    Put put = // 6098
        Put.newBuilder() // 6099
            .namespace(namespace1) // 6100
            .table(TABLE_1) // 6101
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6102
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6103
            .intValue(BALANCE, 100) // 6104
            .build(); // 6105
    String transactionId = UUID.randomUUID().toString(); // 6106
    PrepareMutationComposer prepareMutationComposer = // 6107
        new PrepareMutationComposer( // 6108
            transactionId, // 6109
            System.currentTimeMillis() - (RecoveryHandler.TRANSACTION_LIFETIME_MILLIS + 1), // 6110
            new TransactionTableMetadataManager(admin, 0)); // 6111
    prepareMutationComposer.add(put, result.map(TransactionResult::new).orElse(null)); // 6112
    originalStorage.mutate(prepareMutationComposer.get()); // 6113

    // Act Assert
    DistributedTransaction transaction = begin(manager, readOnly); // 6116
    List<Result> results = // 6117
        transaction.scan( // 6118
            Scan.newBuilder() // 6119
                .namespace(namespace1) // 6120
                .table(TABLE_1) // 6121
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6122
                .where(column(BALANCE).isEqualToInt(INITIAL_BALANCE)) // 6123
                .build()); // 6124
    transaction.commit(); // 6125

    assertThat(results).hasSize(2); // 6127
    assertThat(results.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 6128
    assertThat(results.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(0); // 6129
    assertThat(results.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 6130
    assertThat(results.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 6131
    assertThat(results.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 6132
    assertThat(results.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 6133
  } // 6134

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyMode") // 6137
  void // 6138
      scan_WithConjunction_ForCommittedRecordWhoseBeforeImageMatchesConjunction_ShouldNotReturnRecord( // 6139
          Isolation isolation, boolean readOnly) // 6140
          throws UnknownTransactionStatusException, CrudException, ExecutionException, // 6141
              CommitException { // 6142
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 6144
    manager.mutate( // 6145
        Arrays.asList( // 6146
            Insert.newBuilder() // 6147
                .namespace(namespace1) // 6148
                .table(TABLE_1) // 6149
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6150
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6151
                .intValue(BALANCE, INITIAL_BALANCE) // 6152
                .build(), // 6153
            Insert.newBuilder() // 6154
                .namespace(namespace1) // 6155
                .table(TABLE_1) // 6156
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6157
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 6158
                .intValue(BALANCE, INITIAL_BALANCE) // 6159
                .build())); // 6160

    // Create a committed record with before image to simulate an old committed record that has both
    // after and before images
    Optional<Result> result = // 6164
        originalStorage.get( // 6165
            Get.newBuilder() // 6166
                .namespace(namespace1) // 6167
                .table(TABLE_1) // 6168
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6169
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6170
                .build()); // 6171
    Put put = // 6172
        Put.newBuilder() // 6173
            .namespace(namespace1) // 6174
            .table(TABLE_1) // 6175
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6176
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6177
            .intValue(BALANCE, 100) // 6178
            .build(); // 6179
    String transactionId = UUID.randomUUID().toString(); // 6180
    PrepareMutationComposer prepareMutationComposer = // 6181
        new PrepareMutationComposer( // 6182
            transactionId, // 6183
            System.currentTimeMillis() - (RecoveryHandler.TRANSACTION_LIFETIME_MILLIS + 1), // 6184
            new TransactionTableMetadataManager(admin, 0)); // 6185
    prepareMutationComposer.add(put, result.map(TransactionResult::new).orElse(null)); // 6186
    originalStorage.mutate(prepareMutationComposer.get()); // 6187
    originalStorage.put( // 6188
        Put.newBuilder() // 6189
            .namespace(namespace1) // 6190
            .table(TABLE_1) // 6191
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6192
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6193
            .intValue(Attribute.STATE, TransactionState.COMMITTED.get()) // 6194
            .bigIntValue(Attribute.COMMITTED_AT, System.currentTimeMillis()) // 6195
            .build()); // 6196

    // Act Assert
    DistributedTransaction transaction = begin(manager, readOnly); // 6199
    List<Result> results = // 6200
        transaction.scan( // 6201
            Scan.newBuilder() // 6202
                .namespace(namespace1) // 6203
                .table(TABLE_1) // 6204
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6205
                .where(column(BALANCE).isEqualToInt(INITIAL_BALANCE)) // 6206
                .build()); // 6207
    transaction.commit(); // 6208

    assertThat(results).hasSize(1); // 6210
    assertThat(results.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 6211
    assertThat(results.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 6212
    assertThat(results.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 6213
  } // 6214

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyMode") // 6217
  void // 6218
      scan_WithConjunctionAndLimit_ForCommittedRecordWhoseBeforeImageMatchesConjunction_ShouldNotReturnRecord( // 6219
          Isolation isolation, boolean readOnly) // 6220
          throws UnknownTransactionStatusException, CrudException, ExecutionException, // 6221
              CommitException { // 6222
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 6224
    manager.mutate( // 6225
        Arrays.asList( // 6226
            Insert.newBuilder() // 6227
                .namespace(namespace1) // 6228
                .table(TABLE_1) // 6229
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6230
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6231
                .intValue(BALANCE, INITIAL_BALANCE) // 6232
                .build(), // 6233
            Insert.newBuilder() // 6234
                .namespace(namespace1) // 6235
                .table(TABLE_1) // 6236
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6237
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 6238
                .intValue(BALANCE, INITIAL_BALANCE) // 6239
                .build(), // 6240
            Insert.newBuilder() // 6241
                .namespace(namespace1) // 6242
                .table(TABLE_1) // 6243
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6244
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 2)) // 6245
                .intValue(BALANCE, INITIAL_BALANCE) // 6246
                .build(), // 6247
            Insert.newBuilder() // 6248
                .namespace(namespace1) // 6249
                .table(TABLE_1) // 6250
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6251
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 3)) // 6252
                .intValue(BALANCE, INITIAL_BALANCE) // 6253
                .build())); // 6254

    // Create a committed record with before image to simulate an old committed record that has both
    // after and before images
    Optional<Result> result = // 6258
        originalStorage.get( // 6259
            Get.newBuilder() // 6260
                .namespace(namespace1) // 6261
                .table(TABLE_1) // 6262
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6263
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6264
                .build()); // 6265
    Put put = // 6266
        Put.newBuilder() // 6267
            .namespace(namespace1) // 6268
            .table(TABLE_1) // 6269
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6270
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6271
            .intValue(BALANCE, 100) // 6272
            .build(); // 6273
    String transactionId = UUID.randomUUID().toString(); // 6274
    PrepareMutationComposer prepareMutationComposer = // 6275
        new PrepareMutationComposer( // 6276
            transactionId, // 6277
            System.currentTimeMillis() - (RecoveryHandler.TRANSACTION_LIFETIME_MILLIS + 1), // 6278
            new TransactionTableMetadataManager(admin, 0)); // 6279
    prepareMutationComposer.add(put, result.map(TransactionResult::new).orElse(null)); // 6280
    originalStorage.mutate(prepareMutationComposer.get()); // 6281
    originalStorage.put( // 6282
        Put.newBuilder() // 6283
            .namespace(namespace1) // 6284
            .table(TABLE_1) // 6285
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6286
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6287
            .intValue(Attribute.STATE, TransactionState.COMMITTED.get()) // 6288
            .bigIntValue(Attribute.COMMITTED_AT, System.currentTimeMillis()) // 6289
            .build()); // 6290

    // Act Assert
    DistributedTransaction transaction = begin(manager, readOnly); // 6293
    List<Result> results = // 6294
        transaction.scan( // 6295
            Scan.newBuilder() // 6296
                .namespace(namespace1) // 6297
                .table(TABLE_1) // 6298
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6299
                .where(column(BALANCE).isEqualToInt(INITIAL_BALANCE)) // 6300
                .limit(2) // 6301
                .build()); // 6302
    transaction.commit(); // 6303

    assertThat(results).hasSize(2); // 6305
    assertThat(results.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 6306
    assertThat(results.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 6307
    assertThat(results.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 6308
    assertThat(results.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 6309
    assertThat(results.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(2); // 6310
    assertThat(results.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 6311
  } // 6312

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyMode") // 6315
  void // 6316
      getScanner_WithConjunction_ForPreparedRecordWhoseBeforeImageMatchesConjunction_ShouldReturnRecordAfterLazyRecovery( // 6317
          Isolation isolation, boolean readOnly) // 6318
          throws UnknownTransactionStatusException, CrudException, ExecutionException, // 6319
              CommitException { // 6320
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 6322
    manager.mutate( // 6323
        Arrays.asList( // 6324
            Insert.newBuilder() // 6325
                .namespace(namespace1) // 6326
                .table(TABLE_1) // 6327
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6328
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6329
                .intValue(BALANCE, INITIAL_BALANCE) // 6330
                .build(), // 6331
            Insert.newBuilder() // 6332
                .namespace(namespace1) // 6333
                .table(TABLE_1) // 6334
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6335
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 6336
                .intValue(BALANCE, INITIAL_BALANCE) // 6337
                .build())); // 6338

    // Create a prepared record without before image
    Optional<Result> result = // 6341
        originalStorage.get( // 6342
            Get.newBuilder() // 6343
                .namespace(namespace1) // 6344
                .table(TABLE_1) // 6345
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6346
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6347
                .build()); // 6348
    Put put = // 6349
        Put.newBuilder() // 6350
            .namespace(namespace1) // 6351
            .table(TABLE_1) // 6352
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6353
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6354
            .intValue(BALANCE, 100) // 6355
            .build(); // 6356
    String transactionId = UUID.randomUUID().toString(); // 6357
    PrepareMutationComposer prepareMutationComposer = // 6358
        new PrepareMutationComposer( // 6359
            transactionId, // 6360
            System.currentTimeMillis() - (RecoveryHandler.TRANSACTION_LIFETIME_MILLIS + 1), // 6361
            new TransactionTableMetadataManager(admin, 0)); // 6362
    prepareMutationComposer.add(put, result.map(TransactionResult::new).orElse(null)); // 6363
    originalStorage.mutate(prepareMutationComposer.get()); // 6364

    // Act Assert
    DistributedTransaction transaction = begin(manager, readOnly); // 6367
    List<Result> results; // 6368
    try (TransactionCrudOperable.Scanner scanner = // 6369
        transaction.getScanner( // 6370
            Scan.newBuilder() // 6371
                .namespace(namespace1) // 6372
                .table(TABLE_1) // 6373
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6374
                .where(column(BALANCE).isEqualToInt(INITIAL_BALANCE)) // 6375
                .build())) { // 6376
      results = scanner.all(); // 6377
    } // 6378
    transaction.commit(); // 6379

    assertThat(results).hasSize(2); // 6381
    assertThat(results.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 6382
    assertThat(results.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(0); // 6383
    assertThat(results.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 6384
    assertThat(results.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 6385
    assertThat(results.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 6386
    assertThat(results.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 6387
  } // 6388

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyMode") // 6391
  void // 6392
      getScanner_WithConjunction_ForCommittedRecordWhoseBeforeImageMatchesConjunction_ShouldNotReturnRecord( // 6393
          Isolation isolation, boolean readOnly) // 6394
          throws UnknownTransactionStatusException, CrudException, ExecutionException, // 6395
              CommitException { // 6396
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 6398
    manager.mutate( // 6399
        Arrays.asList( // 6400
            Insert.newBuilder() // 6401
                .namespace(namespace1) // 6402
                .table(TABLE_1) // 6403
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6404
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6405
                .intValue(BALANCE, INITIAL_BALANCE) // 6406
                .build(), // 6407
            Insert.newBuilder() // 6408
                .namespace(namespace1) // 6409
                .table(TABLE_1) // 6410
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6411
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 6412
                .intValue(BALANCE, INITIAL_BALANCE) // 6413
                .build())); // 6414

    // Create a committed record with before image to simulate an old committed record that has both
    // after and before images
    Optional<Result> result = // 6418
        originalStorage.get( // 6419
            Get.newBuilder() // 6420
                .namespace(namespace1) // 6421
                .table(TABLE_1) // 6422
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6423
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6424
                .build()); // 6425
    Put put = // 6426
        Put.newBuilder() // 6427
            .namespace(namespace1) // 6428
            .table(TABLE_1) // 6429
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6430
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6431
            .intValue(BALANCE, 100) // 6432
            .build(); // 6433
    String transactionId = UUID.randomUUID().toString(); // 6434
    PrepareMutationComposer prepareMutationComposer = // 6435
        new PrepareMutationComposer( // 6436
            transactionId, // 6437
            System.currentTimeMillis() - (RecoveryHandler.TRANSACTION_LIFETIME_MILLIS + 1), // 6438
            new TransactionTableMetadataManager(admin, 0)); // 6439
    prepareMutationComposer.add(put, result.map(TransactionResult::new).orElse(null)); // 6440
    originalStorage.mutate(prepareMutationComposer.get()); // 6441
    originalStorage.put( // 6442
        Put.newBuilder() // 6443
            .namespace(namespace1) // 6444
            .table(TABLE_1) // 6445
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6446
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6447
            .intValue(Attribute.STATE, TransactionState.COMMITTED.get()) // 6448
            .bigIntValue(Attribute.COMMITTED_AT, System.currentTimeMillis()) // 6449
            .build()); // 6450

    // Act Assert
    DistributedTransaction transaction = begin(manager, readOnly); // 6453
    List<Result> results; // 6454
    try (TransactionCrudOperable.Scanner scanner = // 6455
        transaction.getScanner( // 6456
            Scan.newBuilder() // 6457
                .namespace(namespace1) // 6458
                .table(TABLE_1) // 6459
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6460
                .where(column(BALANCE).isEqualToInt(INITIAL_BALANCE)) // 6461
                .build())) { // 6462
      results = scanner.all(); // 6463
    } // 6464
    transaction.commit(); // 6465

    assertThat(results).hasSize(1); // 6467
    assertThat(results.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 6468
    assertThat(results.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 6469
    assertThat(results.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 6470
  } // 6471

  @ParameterizedTest
  @MethodSource("isolationAndReadOnlyMode") // 6474
  void // 6475
      getScanner_WithConjunctionAndLimit_ForCommittedRecordWhoseBeforeImageMatchesConjunction_ShouldNotReturnRecord( // 6476
          Isolation isolation, boolean readOnly) // 6477
          throws UnknownTransactionStatusException, CrudException, ExecutionException, // 6478
              CommitException { // 6479
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 6481
    manager.mutate( // 6482
        Arrays.asList( // 6483
            Insert.newBuilder() // 6484
                .namespace(namespace1) // 6485
                .table(TABLE_1) // 6486
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6487
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6488
                .intValue(BALANCE, INITIAL_BALANCE) // 6489
                .build(), // 6490
            Insert.newBuilder() // 6491
                .namespace(namespace1) // 6492
                .table(TABLE_1) // 6493
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6494
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 6495
                .intValue(BALANCE, INITIAL_BALANCE) // 6496
                .build(), // 6497
            Insert.newBuilder() // 6498
                .namespace(namespace1) // 6499
                .table(TABLE_1) // 6500
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6501
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 2)) // 6502
                .intValue(BALANCE, INITIAL_BALANCE) // 6503
                .build(), // 6504
            Insert.newBuilder() // 6505
                .namespace(namespace1) // 6506
                .table(TABLE_1) // 6507
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6508
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 3)) // 6509
                .intValue(BALANCE, INITIAL_BALANCE) // 6510
                .build())); // 6511

    // Create a committed record with before image to simulate an old committed record that has both
    // after and before images
    Optional<Result> result = // 6515
        originalStorage.get( // 6516
            Get.newBuilder() // 6517
                .namespace(namespace1) // 6518
                .table(TABLE_1) // 6519
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6520
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6521
                .build()); // 6522
    Put put = // 6523
        Put.newBuilder() // 6524
            .namespace(namespace1) // 6525
            .table(TABLE_1) // 6526
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6527
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6528
            .intValue(BALANCE, 100) // 6529
            .build(); // 6530
    String transactionId = UUID.randomUUID().toString(); // 6531
    PrepareMutationComposer prepareMutationComposer = // 6532
        new PrepareMutationComposer( // 6533
            transactionId, // 6534
            System.currentTimeMillis() - (RecoveryHandler.TRANSACTION_LIFETIME_MILLIS + 1), // 6535
            new TransactionTableMetadataManager(admin, 0)); // 6536
    prepareMutationComposer.add(put, result.map(TransactionResult::new).orElse(null)); // 6537
    originalStorage.mutate(prepareMutationComposer.get()); // 6538
    originalStorage.put( // 6539
        Put.newBuilder() // 6540
            .namespace(namespace1) // 6541
            .table(TABLE_1) // 6542
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6543
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6544
            .intValue(Attribute.STATE, TransactionState.COMMITTED.get()) // 6545
            .bigIntValue(Attribute.COMMITTED_AT, System.currentTimeMillis()) // 6546
            .build()); // 6547

    // Act Assert
    DistributedTransaction transaction = begin(manager, readOnly); // 6550
    List<Result> results; // 6551
    try (TransactionCrudOperable.Scanner scanner = // 6552
        transaction.getScanner( // 6553
            Scan.newBuilder() // 6554
                .namespace(namespace1) // 6555
                .table(TABLE_1) // 6556
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6557
                .where(column(BALANCE).isEqualToInt(INITIAL_BALANCE)) // 6558
                .limit(2) // 6559
                .build())) { // 6560
      results = scanner.all(); // 6561
    } // 6562
    transaction.commit(); // 6563

    assertThat(results).hasSize(2); // 6565
    assertThat(results.get(0).getInt(ACCOUNT_ID)).isEqualTo(0); // 6566
    assertThat(results.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 6567
    assertThat(results.get(0).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 6568
    assertThat(results.get(1).getInt(ACCOUNT_ID)).isEqualTo(0); // 6569
    assertThat(results.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(2); // 6570
    assertThat(results.get(1).getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 6571
  } // 6572

  @ParameterizedTest
  @EnumSource(Isolation.class) // 6575
  void // 6576
      commit_ConflictingExternalUpdate_DifferentGetButSameRecordReturned_ShouldThrowShouldBehaveCorrectly( // 6577
          Isolation isolation) // 6578
          throws UnknownTransactionStatusException, CrudException, RollbackException, // 6579
              CommitException { // 6580
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 6582
    manager.insert( // 6583
        Insert.newBuilder() // 6584
            .namespace(namespace1) // 6585
            .table(TABLE_1) // 6586
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6587
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6588
            .intValue(BALANCE, INITIAL_BALANCE) // 6589
            .build()); // 6590

    // Act Assert
    DistributedTransaction transaction = manager.begin(); // 6593

    // Retrieve the record
    Optional<Result> result = // 6596
        transaction.get( // 6597
            Get.newBuilder() // 6598
                .namespace(namespace1) // 6599
                .table(TABLE_1) // 6600
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6601
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6602
                .build()); // 6603

    assertThat(result).isPresent(); // 6605
    assertThat(result.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 6606
    assertThat(result.get().getInt(ACCOUNT_TYPE)).isEqualTo(0); // 6607
    assertThat(result.get().getInt(BALANCE)).isEqualTo(INITIAL_BALANCE); // 6608

    // Update the balance of the record
    transaction.update( // 6611
        Update.newBuilder() // 6612
            .namespace(namespace1) // 6613
            .table(TABLE_1) // 6614
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6615
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6616
            .condition(updateIf(column(BALANCE).isEqualToInt(INITIAL_BALANCE)).build()) // 6617
            .intValue(BALANCE, 100) // 6618
            .build()); // 6619

    // Update the balance of the record by another transaction
    manager.update( // 6622
        Update.newBuilder() // 6623
            .namespace(namespace1) // 6624
            .table(TABLE_1) // 6625
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6626
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6627
            .intValue(BALANCE, 200) // 6628
            .build()); // 6629

    // Retrieve the record again, but use a different Get object (with a where clause)
    result = // 6632
        transaction.get( // 6633
            Get.newBuilder() // 6634
                .namespace(namespace1) // 6635
                .table(TABLE_1) // 6636
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6637
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6638
                .where(column(BALANCE).isEqualToInt(200)) // 6639
                .build()); // 6640

    assertThat(result).isNotPresent(); // 6642

    // CommitConflictException should be thrown because the record was updated by another
    // transaction
    assertThatThrownBy(transaction::commit).isInstanceOf(CommitConflictException.class); // 6646
    transaction.rollback(); // 6647

    result = // 6649
        manager.get( // 6650
            Get.newBuilder() // 6651
                .namespace(namespace1) // 6652
                .table(TABLE_1) // 6653
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6654
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6655
                .build()); // 6656

    // The record should still exist with the updated balance by the other transaction
    assertThat(result).isPresent(); // 6659
    assertThat(result.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 6660
    assertThat(result.get().getInt(ACCOUNT_TYPE)).isEqualTo(0); // 6661
    assertThat(result.get().getInt(BALANCE)).isEqualTo(200); // 6662
  } // 6663

  @ParameterizedTest
  @EnumSource(Isolation.class) // 6666
  void manager_get_GetGivenForCommittedRecord_ShouldReturnRecord(Isolation isolation) // 6667
      throws TransactionException { // 6668
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 6670
    populateRecord(manager, namespace1, TABLE_1); // 6671
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 6672

    // Act
    Optional<Result> result = manager.get(get); // 6675

    // Assert
    assertThat(result.isPresent()).isTrue(); // 6678
    assertThat(result.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 6679
    assertThat(result.get().getInt(ACCOUNT_TYPE)).isEqualTo(0); // 6680
    assertThat(getBalance(result.get())).isEqualTo(INITIAL_BALANCE); // 6681
  } // 6682

  @ParameterizedTest
  @EnumSource(Isolation.class) // 6685
  void manager_scan_ScanGivenForCommittedRecord_ShouldReturnRecords(Isolation isolation) // 6686
      throws TransactionException { // 6687
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 6689
    populateRecords(manager, namespace1, TABLE_1); // 6690
    Scan scan = prepareScan(1, 0, 2, namespace1, TABLE_1); // 6691

    // Act
    List<Result> results = manager.scan(scan); // 6694

    // Assert
    assertThat(results.size()).isEqualTo(3); // 6697
    assertThat(results.get(0).getInt(ACCOUNT_ID)).isEqualTo(1); // 6698
    assertThat(results.get(0).getInt(ACCOUNT_TYPE)).isEqualTo(0); // 6699
    assertThat(getBalance(results.get(0))).isEqualTo(INITIAL_BALANCE); // 6700

    assertThat(results.get(1).getInt(ACCOUNT_ID)).isEqualTo(1); // 6702
    assertThat(results.get(1).getInt(ACCOUNT_TYPE)).isEqualTo(1); // 6703
    assertThat(getBalance(results.get(1))).isEqualTo(INITIAL_BALANCE); // 6704

    assertThat(results.get(2).getInt(ACCOUNT_ID)).isEqualTo(1); // 6706
    assertThat(results.get(2).getInt(ACCOUNT_TYPE)).isEqualTo(2); // 6707
    assertThat(getBalance(results.get(2))).isEqualTo(INITIAL_BALANCE); // 6708
  } // 6709

  @ParameterizedTest
  @EnumSource(Isolation.class) // 6712
  void manager_getScanner_ScanGivenForCommittedRecord_ShouldReturnRecords(Isolation isolation) // 6713
      throws TransactionException { // 6714
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 6716
    populateRecords(manager, namespace1, TABLE_1); // 6717
    Scan scan = prepareScan(1, 0, 2, namespace1, TABLE_1); // 6718

    // Act Assert
    TransactionManagerCrudOperable.Scanner scanner = manager.getScanner(scan); // 6721

    Optional<Result> result1 = scanner.one(); // 6723
    assertThat(result1).isPresent(); // 6724
    assertThat(result1.get().getInt(ACCOUNT_ID)).isEqualTo(1); // 6725
    assertThat(result1.get().getInt(ACCOUNT_TYPE)).isEqualTo(0); // 6726
    assertThat(getBalance(result1.get())).isEqualTo(INITIAL_BALANCE); // 6727

    Optional<Result> result2 = scanner.one(); // 6729
    assertThat(result2).isPresent(); // 6730
    assertThat(result2.get().getInt(ACCOUNT_ID)).isEqualTo(1); // 6731
    assertThat(result2.get().getInt(ACCOUNT_TYPE)).isEqualTo(1); // 6732
    assertThat(getBalance(result2.get())).isEqualTo(INITIAL_BALANCE); // 6733

    Optional<Result> result3 = scanner.one(); // 6735
    assertThat(result3).isPresent(); // 6736
    assertThat(result3.get().getInt(ACCOUNT_ID)).isEqualTo(1); // 6737
    assertThat(result3.get().getInt(ACCOUNT_TYPE)).isEqualTo(2); // 6738
    assertThat(getBalance(result3.get())).isEqualTo(INITIAL_BALANCE); // 6739

    assertThat(scanner.one()).isNotPresent(); // 6741

    scanner.close(); // 6743
  } // 6744

  @ParameterizedTest
  @EnumSource(Isolation.class) // 6747
  void manager_put_PutGivenForNonExisting_ShouldCreateRecord(Isolation isolation) // 6748
      throws TransactionException { // 6749
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 6751
    int expected = INITIAL_BALANCE; // 6752
    Put put = // 6753
        Put.newBuilder() // 6754
            .namespace(namespace1) // 6755
            .table(TABLE_1) // 6756
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6757
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6758
            .intValue(BALANCE, expected) // 6759
            .build(); // 6760

    // Act
    manager.put(put); // 6763

    // Assert
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 6766
    Optional<Result> result = manager.get(get); // 6767

    assertThat(result.isPresent()).isTrue(); // 6769
    assertThat(getBalance(result.get())).isEqualTo(expected); // 6770
  } // 6771

  @ParameterizedTest
  @EnumSource(Isolation.class) // 6774
  void manager_put_PutGivenForExisting_ShouldUpdateRecord(Isolation isolation) // 6775
      throws TransactionException { // 6776
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 6778
    populateRecord(manager, namespace1, TABLE_1); // 6779

    // Act
    int expected = INITIAL_BALANCE + 100; // 6782
    Put put = // 6783
        Put.newBuilder() // 6784
            .namespace(namespace1) // 6785
            .table(TABLE_1) // 6786
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6787
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6788
            .intValue(BALANCE, expected) // 6789
            .enableImplicitPreRead() // 6790
            .build(); // 6791
    manager.put(put); // 6792

    // Assert
    Optional<Result> actual = manager.get(prepareGet(0, 0, namespace1, TABLE_1)); // 6795

    assertThat(actual.isPresent()).isTrue(); // 6797
    assertThat(getBalance(actual.get())).isEqualTo(expected); // 6798
  } // 6799

  @ParameterizedTest
  @EnumSource(Isolation.class) // 6802
  void manager_insert_InsertGivenForNonExisting_ShouldCreateRecord(Isolation isolation) // 6803
      throws TransactionException { // 6804
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 6806
    int expected = INITIAL_BALANCE; // 6807
    Insert insert = // 6808
        Insert.newBuilder() // 6809
            .namespace(namespace1) // 6810
            .table(TABLE_1) // 6811
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6812
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6813
            .intValue(BALANCE, expected) // 6814
            .build(); // 6815

    // Act
    manager.insert(insert); // 6818

    // Assert
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 6821
    Optional<Result> result = manager.get(get); // 6822

    assertThat(result.isPresent()).isTrue(); // 6824
    assertThat(getBalance(result.get())).isEqualTo(expected); // 6825
  } // 6826

  @ParameterizedTest
  @EnumSource(Isolation.class) // 6829
  void manager_insert_InsertGivenForExisting_ShouldThrowCrudConflictException(Isolation isolation) // 6830
      throws TransactionException { // 6831
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 6833
    populateRecord(manager, namespace1, TABLE_1); // 6834

    // Act Assert
    int expected = INITIAL_BALANCE + 100; // 6837
    Insert insert = // 6838
        Insert.newBuilder() // 6839
            .namespace(namespace1) // 6840
            .table(TABLE_1) // 6841
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6842
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6843
            .intValue(BALANCE, expected) // 6844
            .build(); // 6845

    assertThatThrownBy(() -> manager.insert(insert)).isInstanceOf(CrudConflictException.class); // 6847
  } // 6848

  @ParameterizedTest
  @EnumSource(Isolation.class) // 6851
  void manager_upsert_UpsertGivenForNonExisting_ShouldCreateRecord(Isolation isolation) // 6852
      throws TransactionException { // 6853
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 6855
    int expected = INITIAL_BALANCE; // 6856
    Upsert upsert = // 6857
        Upsert.newBuilder() // 6858
            .namespace(namespace1) // 6859
            .table(TABLE_1) // 6860
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6861
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6862
            .intValue(BALANCE, expected) // 6863
            .build(); // 6864

    // Act
    manager.upsert(upsert); // 6867

    // Assert
    Get get = prepareGet(0, 0, namespace1, TABLE_1); // 6870
    Optional<Result> result = manager.get(get); // 6871

    assertThat(result.isPresent()).isTrue(); // 6873
    assertThat(getBalance(result.get())).isEqualTo(expected); // 6874
  } // 6875

  @ParameterizedTest
  @EnumSource(Isolation.class) // 6878
  void manager_upsert_UpsertGivenForExisting_ShouldUpdateRecord(Isolation isolation) // 6879
      throws TransactionException { // 6880
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 6882
    populateRecord(manager, namespace1, TABLE_1); // 6883

    // Act
    int expected = INITIAL_BALANCE + 100; // 6886
    Upsert upsert = // 6887
        Upsert.newBuilder() // 6888
            .namespace(namespace1) // 6889
            .table(TABLE_1) // 6890
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6891
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6892
            .intValue(BALANCE, expected) // 6893
            .build(); // 6894
    manager.upsert(upsert); // 6895

    // Assert
    Optional<Result> actual = manager.get(prepareGet(0, 0, namespace1, TABLE_1)); // 6898

    assertThat(actual.isPresent()).isTrue(); // 6900
    assertThat(getBalance(actual.get())).isEqualTo(expected); // 6901
  } // 6902

  @ParameterizedTest
  @EnumSource(Isolation.class) // 6905
  void manager_update_UpdateGivenForNonExisting_ShouldDoNothing(Isolation isolation) // 6906
      throws TransactionException { // 6907
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 6909
    Update update = // 6910
        Update.newBuilder() // 6911
            .namespace(namespace1) // 6912
            .table(TABLE_1) // 6913
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6914
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6915
            .intValue(BALANCE, INITIAL_BALANCE) // 6916
            .build(); // 6917

    // Act
    assertThatCode(() -> manager.update(update)).doesNotThrowAnyException(); // 6920

    // Assert
    Optional<Result> actual = manager.get(prepareGet(0, 0, namespace1, TABLE_1)); // 6923

    assertThat(actual).isEmpty(); // 6925
  } // 6926

  @ParameterizedTest
  @EnumSource(Isolation.class) // 6929
  void manager_update_UpdateGivenForExisting_ShouldUpdateRecord(Isolation isolation) // 6930
      throws TransactionException { // 6931
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 6933
    populateRecord(manager, namespace1, TABLE_1); // 6934

    // Act
    int expected = INITIAL_BALANCE + 100; // 6937
    Update update = // 6938
        Update.newBuilder() // 6939
            .namespace(namespace1) // 6940
            .table(TABLE_1) // 6941
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6942
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6943
            .intValue(BALANCE, expected) // 6944
            .build(); // 6945
    manager.update(update); // 6946

    // Assert
    Optional<Result> actual = manager.get(prepareGet(0, 0, namespace1, TABLE_1)); // 6949

    assertThat(actual.isPresent()).isTrue(); // 6951
    assertThat(getBalance(actual.get())).isEqualTo(expected); // 6952
  } // 6953

  @ParameterizedTest
  @EnumSource(Isolation.class) // 6956
  void manager_delete_DeleteGivenForExisting_ShouldDeleteRecord(Isolation isolation) // 6957
      throws TransactionException { // 6958
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 6960
    populateRecord(manager, namespace1, TABLE_1); // 6961
    Delete delete = prepareDelete(0, 0, namespace1, TABLE_1); // 6962

    // Act
    manager.delete(delete); // 6965

    // Assert
    Optional<Result> result = manager.get(prepareGet(0, 0, namespace1, TABLE_1)); // 6968

    assertThat(result.isPresent()).isFalse(); // 6970
  } // 6971

  @ParameterizedTest
  @EnumSource(Isolation.class) // 6974
  void manager_mutate_ShouldMutateRecords(Isolation isolation) throws TransactionException { // 6975
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation); // 6977
    manager.insert( // 6978
        Insert.newBuilder() // 6979
            .namespace(namespace1) // 6980
            .table(TABLE_1) // 6981
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6982
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6983
            .intValue(BALANCE, INITIAL_BALANCE) // 6984
            .build()); // 6985
    manager.insert( // 6986
        Insert.newBuilder() // 6987
            .namespace(namespace1) // 6988
            .table(TABLE_1) // 6989
            .partitionKey(Key.ofInt(ACCOUNT_ID, 1)) // 6990
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 6991
            .intValue(BALANCE, INITIAL_BALANCE) // 6992
            .build()); // 6993

    Update update = // 6995
        Update.newBuilder() // 6996
            .namespace(namespace1) // 6997
            .table(TABLE_1) // 6998
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 6999
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 7000
            .intValue(BALANCE, 1) // 7001
            .build(); // 7002
    Delete delete = prepareDelete(1, 0, namespace1, TABLE_1); // 7003

    // Act
    manager.mutate(Arrays.asList(update, delete)); // 7006

    // Assert
    Optional<Result> result1 = manager.get(prepareGet(0, 0, namespace1, TABLE_1)); // 7009
    Optional<Result> result2 = manager.get(prepareGet(1, 0, namespace1, TABLE_1)); // 7010

    assertThat(result1.isPresent()).isTrue(); // 7012
    assertThat(getBalance(result1.get())).isEqualTo(1); // 7013

    assertThat(result2.isPresent()).isFalse(); // 7015
  } // 7016

  @ParameterizedTest
  @MethodSource("isolationAndOnePhaseCommitEnabled") // 7019
  public void // 7020
      insertAndCommit_SinglePartitionMutationsGiven_ShouldBehaveCorrectlyBasedOnStorageMutationAtomicityUnit( // 7021
          Isolation isolation, boolean onePhaseCommitEnabled) // 7022
          throws TransactionException, ExecutionException, CoordinatorException { // 7023
    if (isGroupCommitEnabled() && onePhaseCommitEnabled) { // 7024
      // Enabling both one-phase commit and group commit is not supported
      return; // 7026
    } // 7027

    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation, onePhaseCommitEnabled); // 7030
    DistributedTransaction transaction = manager.begin(); // 7031

    // Act
    transaction.insert( // 7034
        Insert.newBuilder() // 7035
            .namespace(namespace1) // 7036
            .table(TABLE_1) // 7037
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 7038
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 7039
            .intValue(BALANCE, 100) // 7040
            .build()); // 7041
    transaction.insert( // 7042
        Insert.newBuilder() // 7043
            .namespace(namespace1) // 7044
            .table(TABLE_1) // 7045
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 7046
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 7047
            .intValue(BALANCE, 200) // 7048
            .build()); // 7049
    transaction.commit(); // 7050

    // Assert
    StorageInfo storageInfo = admin.getStorageInfo(namespace1); // 7053
    switch (storageInfo.getMutationAtomicityUnit()) { // 7054
      case RECORD: // 7055
        // twice for prepare, twice for commit
        verify(storage, times(4)).mutate(anyList()); // 7057

        // commit-state should occur
        if (isGroupCommitEnabled()) { // 7060
          verify(coordinator) // 7061
              .putStateForGroupCommit( // 7062
                  anyString(), anyList(), any(TransactionState.class), anyLong()); // 7063
          return; // 7064
        } // 7065
        verify(coordinator).putState(any(Coordinator.State.class)); // 7066
        break; // 7067
      case PARTITION: // 7068
      case TABLE: // 7069
      case NAMESPACE: // 7070
      case STORAGE: // 7071
        if (onePhaseCommitEnabled && isolation != Isolation.SERIALIZABLE) { // 7072
          // one-phase commit, so only one mutation call
          verify(storage).mutate(anyList()); // 7074

          // no commit-state should occur
          verify(coordinator, never()).putState(any(Coordinator.State.class)); // 7077
        } else { // 7078
          // one for prepare, one for commit
          verify(storage, times(2)).mutate(anyList()); // 7080

          // commit-state should occur
          if (isGroupCommitEnabled()) { // 7083
            verify(coordinator) // 7084
                .putStateForGroupCommit( // 7085
                    anyString(), anyList(), any(TransactionState.class), anyLong()); // 7086
          } else { // 7087
            verify(coordinator).putState(any(Coordinator.State.class)); // 7088
          } // 7089
        } // 7090
        break; // 7091
      default: // 7092
        throw new AssertionError(); // 7093
    } // 7094

    Optional<Result> result1 = // 7096
        manager.get( // 7097
            Get.newBuilder() // 7098
                .namespace(namespace1) // 7099
                .table(TABLE_1) // 7100
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 7101
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 7102
                .build()); // 7103
    assertThat(result1.isPresent()).isTrue(); // 7104
    assertThat(result1.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 7105
    assertThat(result1.get().getInt(ACCOUNT_TYPE)).isEqualTo(0); // 7106
    assertThat(result1.get().getInt(BALANCE)).isEqualTo(100); // 7107

    Optional<Result> result2 = // 7109
        manager.get( // 7110
            Get.newBuilder() // 7111
                .namespace(namespace1) // 7112
                .table(TABLE_1) // 7113
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 7114
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 1)) // 7115
                .build()); // 7116
    assertThat(result2.isPresent()).isTrue(); // 7117
    assertThat(result2.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 7118
    assertThat(result2.get().getInt(ACCOUNT_TYPE)).isEqualTo(1); // 7119
    assertThat(result2.get().getInt(BALANCE)).isEqualTo(200); // 7120
  } // 7121

  @ParameterizedTest
  @MethodSource("isolationAndOnePhaseCommitEnabled") // 7124
  public void // 7125
      insertAndCommit_TwoPartitionsMutationsGiven_ShouldBehaveCorrectlyBasedOnStorageMutationAtomicityUnit( // 7126
          Isolation isolation, boolean onePhaseCommitEnabled) // 7127
          throws TransactionException, ExecutionException, CoordinatorException { // 7128
    if (isGroupCommitEnabled() && onePhaseCommitEnabled) { // 7129
      // Enabling both one-phase commit and group commit is not supported
      return; // 7131
    } // 7132

    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation, onePhaseCommitEnabled); // 7135
    DistributedTransaction transaction = manager.begin(); // 7136

    // Act
    transaction.insert( // 7139
        Insert.newBuilder() // 7140
            .namespace(namespace1) // 7141
            .table(TABLE_1) // 7142
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 7143
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 7144
            .intValue(BALANCE, 100) // 7145
            .build()); // 7146
    transaction.insert( // 7147
        Insert.newBuilder() // 7148
            .namespace(namespace1) // 7149
            .table(TABLE_1) // 7150
            .partitionKey(Key.ofInt(ACCOUNT_ID, 1)) // 7151
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 7152
            .intValue(BALANCE, 200) // 7153
            .build()); // 7154
    transaction.commit(); // 7155

    // Assert
    StorageInfo storageInfo = admin.getStorageInfo(namespace1); // 7158
    switch (storageInfo.getMutationAtomicityUnit()) { // 7159
      case RECORD: // 7160
      case PARTITION: // 7161
        // twice for prepare, twice for commit
        verify(storage, times(4)).mutate(anyList()); // 7163

        // commit-state should occur
        if (isGroupCommitEnabled()) { // 7166
          verify(coordinator) // 7167
              .putStateForGroupCommit( // 7168
                  anyString(), anyList(), any(TransactionState.class), anyLong()); // 7169
        } else { // 7170
          verify(coordinator).putState(any(Coordinator.State.class)); // 7171
        } // 7172
        break; // 7173
      case TABLE: // 7174
      case NAMESPACE: // 7175
      case STORAGE: // 7176
        if (onePhaseCommitEnabled && isolation != Isolation.SERIALIZABLE) { // 7177
          // one-phase commit, so only one mutation call
          verify(storage).mutate(anyList()); // 7179

          // no commit-state should occur
          verify(coordinator, never()).putState(any(Coordinator.State.class)); // 7182
        } else { // 7183
          // one for prepare, one for commit
          verify(storage, times(2)).mutate(anyList()); // 7185

          // commit-state should occur
          if (isGroupCommitEnabled()) { // 7188
            verify(coordinator) // 7189
                .putStateForGroupCommit( // 7190
                    anyString(), anyList(), any(TransactionState.class), anyLong()); // 7191
          } else { // 7192
            verify(coordinator).putState(any(Coordinator.State.class)); // 7193
          } // 7194
        } // 7195
        break; // 7196
      default: // 7197
        throw new AssertionError(); // 7198
    } // 7199

    Optional<Result> result1 = // 7201
        manager.get( // 7202
            Get.newBuilder() // 7203
                .namespace(namespace1) // 7204
                .table(TABLE_1) // 7205
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 7206
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 7207
                .build()); // 7208
    assertThat(result1.isPresent()).isTrue(); // 7209
    assertThat(result1.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 7210
    assertThat(result1.get().getInt(ACCOUNT_TYPE)).isEqualTo(0); // 7211
    assertThat(result1.get().getInt(BALANCE)).isEqualTo(100); // 7212

    Optional<Result> result2 = // 7214
        manager.get( // 7215
            Get.newBuilder() // 7216
                .namespace(namespace1) // 7217
                .table(TABLE_1) // 7218
                .partitionKey(Key.ofInt(ACCOUNT_ID, 1)) // 7219
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 7220
                .build()); // 7221
    assertThat(result2.isPresent()).isTrue(); // 7222
    assertThat(result2.get().getInt(ACCOUNT_ID)).isEqualTo(1); // 7223
    assertThat(result2.get().getInt(ACCOUNT_TYPE)).isEqualTo(0); // 7224
    assertThat(result2.get().getInt(BALANCE)).isEqualTo(200); // 7225
  } // 7226

  @ParameterizedTest
  @MethodSource("isolationAndOnePhaseCommitEnabled") // 7229
  public void // 7230
      insertAndCommit_TwoNamespacesMutationsGiven_ShouldBehaveCorrectlyBasedOnStorageMutationAtomicityUnit( // 7231
          Isolation isolation, boolean onePhaseCommitEnabled) // 7232
          throws TransactionException, ExecutionException, CoordinatorException { // 7233
    if (isGroupCommitEnabled() && onePhaseCommitEnabled) { // 7234
      // Enabling both one-phase commit and group commit is not supported
      return; // 7236
    } // 7237

    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(isolation, onePhaseCommitEnabled); // 7240
    DistributedTransaction transaction = manager.begin(); // 7241

    // Act
    transaction.insert( // 7244
        Insert.newBuilder() // 7245
            .namespace(namespace1) // 7246
            .table(TABLE_1) // 7247
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 7248
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 7249
            .intValue(BALANCE, 100) // 7250
            .build()); // 7251
    transaction.insert( // 7252
        Insert.newBuilder() // 7253
            .namespace(namespace2) // 7254
            .table(TABLE_2) // 7255
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 7256
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 7257
            .intValue(BALANCE, 200) // 7258
            .build()); // 7259
    transaction.commit(); // 7260

    // Assert
    StorageInfo storageInfo1 = admin.getStorageInfo(namespace1); // 7263
    StorageInfo storageInfo2 = admin.getStorageInfo(namespace2); // 7264
    if (!storageInfo1.getStorageName().equals(storageInfo2.getStorageName())) { // 7265
      // different storages

      // twice for prepare, twice for commit
      verify(storage, times(4)).mutate(anyList()); // 7269

      // commit-state should occur
      if (isGroupCommitEnabled()) { // 7272
        verify(coordinator) // 7273
            .putStateForGroupCommit(anyString(), anyList(), any(TransactionState.class), anyLong()); // 7274
      } else { // 7275
        verify(coordinator).putState(any(Coordinator.State.class)); // 7276
      } // 7277
    } else { // 7278
      // same storage
      switch (storageInfo1.getMutationAtomicityUnit()) { // 7280
        case RECORD: // 7281
        case PARTITION: // 7282
        case TABLE: // 7283
        case NAMESPACE: // 7284
          // twice for prepare, twice for commit
          verify(storage, times(4)).mutate(anyList()); // 7286

          // commit-state should occur
          if (isGroupCommitEnabled()) { // 7289
            verify(coordinator) // 7290
                .putStateForGroupCommit( // 7291
                    anyString(), anyList(), any(TransactionState.class), anyLong()); // 7292
          } else { // 7293
            verify(coordinator).putState(any(Coordinator.State.class)); // 7294
          } // 7295
          break; // 7296
        case STORAGE: // 7297
          if (onePhaseCommitEnabled && isolation != Isolation.SERIALIZABLE) { // 7298
            // one-phase commit, so only one mutation call
            verify(storage).mutate(anyList()); // 7300

            // no commit-state should occur
            verify(coordinator, never()).putState(any(Coordinator.State.class)); // 7303
          } else { // 7304
            // one for prepare, one for commit
            verify(storage, times(2)).mutate(anyList()); // 7306

            // commit-state should occur
            if (isGroupCommitEnabled()) { // 7309
              verify(coordinator) // 7310
                  .putStateForGroupCommit( // 7311
                      anyString(), anyList(), any(TransactionState.class), anyLong()); // 7312
            } else { // 7313
              verify(coordinator).putState(any(Coordinator.State.class)); // 7314
            } // 7315
          } // 7316
          break; // 7317
        default: // 7318
          throw new AssertionError(); // 7319
      } // 7320
    } // 7321

    Optional<Result> result1 = // 7323
        manager.get( // 7324
            Get.newBuilder() // 7325
                .namespace(namespace1) // 7326
                .table(TABLE_1) // 7327
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 7328
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 7329
                .build()); // 7330
    assertThat(result1.isPresent()).isTrue(); // 7331
    assertThat(result1.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 7332
    assertThat(result1.get().getInt(ACCOUNT_TYPE)).isEqualTo(0); // 7333
    assertThat(result1.get().getInt(BALANCE)).isEqualTo(100); // 7334

    Optional<Result> result2 = // 7336
        manager.get( // 7337
            Get.newBuilder() // 7338
                .namespace(namespace2) // 7339
                .table(TABLE_2) // 7340
                .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 7341
                .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 7342
                .build()); // 7343
    assertThat(result2.isPresent()).isTrue(); // 7344
    assertThat(result2.get().getInt(ACCOUNT_ID)).isEqualTo(0); // 7345
    assertThat(result2.get().getInt(ACCOUNT_TYPE)).isEqualTo(0); // 7346
    assertThat(result2.get().getInt(BALANCE)).isEqualTo(200); // 7347
  } // 7348

  @Test
  @EnabledIf("isGroupCommitEnabled") // 7351
  void put_WhenTheOtherTransactionsIsDelayed_ShouldBeCommittedWithoutBlocked() throws Exception { // 7352
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(Isolation.SNAPSHOT); // 7354

    // Act
    DistributedTransaction slowTxn = manager.begin(); // 7357
    DistributedTransaction fastTxn = manager.begin(); // 7358
    fastTxn.put(preparePut(0, 0, namespace1, TABLE_1)); // 7359

    assertTimeout(Duration.ofSeconds(10), fastTxn::commit); // 7361

    slowTxn.put(preparePut(1, 0, namespace1, TABLE_1)); // 7363
    slowTxn.commit(); // 7364

    // Assert
    DistributedTransaction validationTxn = manager.beginReadOnly(); // 7367
    assertThat(validationTxn.get(prepareGet(0, 0, namespace1, TABLE_1))).isPresent(); // 7368
    assertThat(validationTxn.get(prepareGet(1, 0, namespace1, TABLE_1))).isPresent(); // 7369
    validationTxn.commit(); // 7370

    assertThat(coordinator.getState(slowTxn.getId()).get().getState()) // 7372
        .isEqualTo(TransactionState.COMMITTED); // 7373
    assertThat(coordinator.getState(fastTxn.getId()).get().getState()) // 7374
        .isEqualTo(TransactionState.COMMITTED); // 7375
  } // 7376

  @Test
  @EnabledIf("isGroupCommitEnabled") // 7379
  void put_WhenTheOtherTransactionsFails_ShouldBeCommittedWithoutBlocked() throws Exception { // 7380
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(Isolation.SNAPSHOT); // 7382
    doThrow(PreparationConflictException.class).when(commit).prepareRecords(any()); // 7383

    // Act
    DistributedTransaction failingTxn = manager.begin(); // 7386
    DistributedTransaction successTxn = manager.begin(); // 7387
    failingTxn.put(preparePut(0, 0, namespace1, TABLE_1)); // 7388
    successTxn.put(preparePut(1, 0, namespace1, TABLE_1)); // 7389

    // This transaction will be committed after the other transaction in the same group is removed.
    assertTimeout( // 7392
        Duration.ofSeconds(10), // 7393
        () -> { // 7394
          try { // 7395
            failingTxn.commit(); // 7396
            fail(); // 7397
          } catch (CommitConflictException e) { // 7398
            // Expected
          } finally { // 7400
            reset(commit); // 7401
          } // 7402
        }); // 7403
    assertTimeout(Duration.ofSeconds(10), successTxn::commit); // 7404

    // Assert
    DistributedTransaction validationTxn = manager.beginReadOnly(); // 7407
    assertThat(validationTxn.get(prepareGet(0, 0, namespace1, TABLE_1))).isEmpty(); // 7408
    assertThat(validationTxn.get(prepareGet(1, 0, namespace1, TABLE_1))).isPresent(); // 7409
    validationTxn.commit(); // 7410

    assertThat(coordinator.getState(failingTxn.getId()).get().getState()) // 7412
        .isEqualTo(TransactionState.ABORTED); // 7413
    assertThat(coordinator.getState(successTxn.getId()).get().getState()) // 7414
        .isEqualTo(TransactionState.COMMITTED); // 7415
  } // 7416

  @Test
  @EnabledIf("isGroupCommitEnabled") // 7419
  void put_WhenTransactionFailsDueToConflict_ShouldBeAbortedWithoutBlocked() throws Exception { // 7420
    // Arrange
    ConsensusCommitManager manager = createConsensusCommitManager(Isolation.SERIALIZABLE); // 7422

    // Act
    DistributedTransaction failingTxn = manager.begin(); // 7425
    DistributedTransaction successTxn = manager.begin(); // 7426
    failingTxn.get(prepareGet(1, 0, namespace1, TABLE_1)); // 7427
    failingTxn.put(preparePut(0, 0, namespace1, TABLE_1)); // 7428
    successTxn.put(preparePut(1, 0, namespace1, TABLE_1)); // 7429

    // This transaction will be committed after the other transaction in the same group
    // is moved to a delayed group.
    assertTimeout(Duration.ofSeconds(10), successTxn::commit); // 7433
    assertTimeout( // 7434
        Duration.ofSeconds(10), // 7435
        () -> { // 7436
          try { // 7437
            failingTxn.commit(); // 7438
            fail(); // 7439
          } catch (CommitConflictException e) { // 7440
            // Expected
          } // 7442
        }); // 7443

    // Assert
    DistributedTransaction validationTxn = manager.beginReadOnly(); // 7446
    assertThat(validationTxn.get(prepareGet(0, 0, namespace1, TABLE_1))).isEmpty(); // 7447
    assertThat(validationTxn.get(prepareGet(1, 0, namespace1, TABLE_1))).isPresent(); // 7448
    validationTxn.commit(); // 7449

    assertThat(coordinator.getState(failingTxn.getId()).get().getState()) // 7451
        .isEqualTo(TransactionState.ABORTED); // 7452
    assertThat(coordinator.getState(successTxn.getId()).get().getState()) // 7453
        .isEqualTo(TransactionState.COMMITTED); // 7454
  } // 7455

  @Test
  @EnabledIf("isGroupCommitEnabled") // 7458
  void put_WhenAllTransactionsAbort_ShouldBeAbortedProperly() throws Exception { // 7459
    // Act
    ConsensusCommitManager manager = createConsensusCommitManager(Isolation.SERIALIZABLE); // 7461
    DistributedTransaction failingTxn1 = manager.begin(); // 7462
    DistributedTransaction failingTxn2 = manager.begin(); // 7463

    doThrow(PreparationConflictException.class).when(commit).prepareRecords(any()); // 7465

    failingTxn1.put(preparePut(0, 0, namespace1, TABLE_1)); // 7467
    failingTxn2.put(preparePut(1, 0, namespace1, TABLE_1)); // 7468

    try { // 7470
      assertThat(catchThrowable(failingTxn1::commit)).isInstanceOf(CommitConflictException.class); // 7471
      assertThat(catchThrowable(failingTxn2::commit)).isInstanceOf(CommitConflictException.class); // 7472
    } finally { // 7473
      reset(commit); // 7474
    } // 7475

    // Assert
    DistributedTransaction validationTxn = manager.beginReadOnly(); // 7478
    assertThat(validationTxn.get(prepareGet(0, 0, namespace1, TABLE_1))).isEmpty(); // 7479
    assertThat(validationTxn.get(prepareGet(1, 0, namespace1, TABLE_1))).isEmpty(); // 7480
    validationTxn.commit(); // 7481

    assertThat(coordinator.getState(failingTxn1.getId()).get().getState()) // 7483
        .isEqualTo(TransactionState.ABORTED); // 7484
    assertThat(coordinator.getState(failingTxn2.getId()).get().getState()) // 7485
        .isEqualTo(TransactionState.ABORTED); // 7486
  } // 7487

  private DistributedTransaction prepareTransfer( // 7489
      ConsensusCommitManager manager, // 7490
      int fromId, // 7491
      String fromNamespace, // 7492
      String fromTable, // 7493
      int toId, // 7494
      String toNamespace, // 7495
      String toTable, // 7496
      int amount) // 7497
      throws TransactionException { // 7498
    boolean differentTables = toNamespace.equals(fromNamespace) || !toTable.equals(fromTable); // 7499

    DistributedTransaction transaction = manager.begin(); // 7501

    List<Get> fromGets = prepareGets(fromNamespace, fromTable); // 7503
    List<Get> toGets = differentTables ? prepareGets(toNamespace, toTable) : fromGets; // 7504

    Optional<Result> fromResult = transaction.get(fromGets.get(fromId)); // 7506
    assertThat(fromResult).isPresent(); // 7507

    Optional<Result> toResult = transaction.get(toGets.get(toId)); // 7509
    assertThat(toResult).isPresent(); // 7510

    List<Put> fromPuts = preparePuts(fromNamespace, fromTable); // 7512
    List<Put> toPuts = differentTables ? preparePuts(toNamespace, toTable) : fromPuts; // 7513

    transaction.put( // 7515
        Put.newBuilder(fromPuts.get(fromId)) // 7516
            .intValue(BALANCE, getBalance(fromResult.get()) - amount) // 7517
            .build()); // 7518
    transaction.put( // 7519
        Put.newBuilder(toPuts.get(toId)) // 7520
            .intValue(BALANCE, getBalance(toResult.get()) + amount) // 7521
            .build()); // 7522

    return transaction; // 7524
  } // 7525

  private DistributedTransaction prepareDeletes( // 7527
      ConsensusCommitManager manager, // 7528
      int one, // 7529
      String namespace, // 7530
      String table, // 7531
      int another, // 7532
      String anotherNamespace, // 7533
      String anotherTable) // 7534
      throws TransactionException { // 7535
    boolean differentTables = !table.equals(anotherTable); // 7536

    DistributedTransaction transaction = manager.begin(); // 7538

    List<Get> gets = prepareGets(namespace, table); // 7540
    List<Get> anotherGets = differentTables ? prepareGets(anotherNamespace, anotherTable) : gets; // 7541
    transaction.get(gets.get(one)); // 7542
    transaction.get(anotherGets.get(another)); // 7543

    List<Delete> deletes = prepareDeletes(namespace, table); // 7545
    List<Delete> anotherDeletes = // 7546
        differentTables ? prepareDeletes(anotherNamespace, anotherTable) : deletes; // 7547
    transaction.delete(deletes.get(one)); // 7548
    transaction.delete(anotherDeletes.get(another)); // 7549

    return transaction; // 7551
  } // 7552

  private void populateRecord(ConsensusCommitManager manager, String namespace, String table) // 7554
      throws TransactionException { // 7555
    manager.insert( // 7556
        Insert.newBuilder() // 7557
            .namespace(namespace) // 7558
            .table(table) // 7559
            .partitionKey(Key.ofInt(ACCOUNT_ID, 0)) // 7560
            .clusteringKey(Key.ofInt(ACCOUNT_TYPE, 0)) // 7561
            .intValue(BALANCE, INITIAL_BALANCE) // 7562
            .build()); // 7563
  } // 7564

  private void populateRecords(ConsensusCommitManager manager, String namespace, String table) // 7566
      throws TransactionException { // 7567
    DistributedTransaction transaction = manager.begin(); // 7568
    for (int i = 0; i < NUM_ACCOUNTS; i++) { // 7569
      for (int j = 0; j < NUM_TYPES; j++) { // 7570
        Key partitionKey = Key.ofInt(ACCOUNT_ID, i); // 7571
        Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, j); // 7572
        Insert insert = // 7573
            Insert.newBuilder() // 7574
                .namespace(namespace) // 7575
                .table(table) // 7576
                .partitionKey(partitionKey) // 7577
                .clusteringKey(clusteringKey) // 7578
                .intValue(BALANCE, INITIAL_BALANCE) // 7579
                .build(); // 7580
        transaction.insert(insert); // 7581
      } // 7582
    } // 7583
    transaction.commit(); // 7584
  } // 7585

  private String populatePreparedRecordAndCoordinatorStateRecord( // 7587
      DistributedStorage storage, // 7588
      String namespace, // 7589
      String table, // 7590
      TransactionState recordState, // 7591
      long preparedAt, // 7592
      TransactionState coordinatorState, // 7593
      CommitType commitType) // 7594
      throws ExecutionException, CoordinatorException { // 7595
    Key partitionKey = Key.ofInt(ACCOUNT_ID, 0); // 7596
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, 0); // 7597

    String ongoingTxId; // 7599
    CoordinatorGroupCommitKeyManipulator keyManipulator = // 7600
        new CoordinatorGroupCommitKeyManipulator(); // 7601
    if (commitType == CommitType.NORMAL_COMMIT) { // 7602
      ongoingTxId = ANY_ID_2; // 7603
    } else { // 7604
      ongoingTxId = keyManipulator.fullKey(keyManipulator.generateParentKey(), ANY_ID_2); // 7605
    } // 7606

    Put put = // 7608
        Put.newBuilder() // 7609
            .namespace(namespace) // 7610
            .table(table) // 7611
            .partitionKey(partitionKey) // 7612
            .clusteringKey(clusteringKey) // 7613
            .intValue(BALANCE, NEW_BALANCE) // 7614
            .textValue(Attribute.ID, ongoingTxId) // 7615
            .intValue(Attribute.STATE, recordState.get()) // 7616
            .intValue(Attribute.VERSION, 2) // 7617
            .bigIntValue(Attribute.PREPARED_AT, preparedAt) // 7618
            .intValue(Attribute.BEFORE_PREFIX + BALANCE, INITIAL_BALANCE) // 7619
            .textValue(Attribute.BEFORE_ID, ANY_ID_1) // 7620
            .intValue(Attribute.BEFORE_STATE, TransactionState.COMMITTED.get()) // 7621
            .intValue(Attribute.BEFORE_VERSION, 1) // 7622
            .bigIntValue(Attribute.BEFORE_PREPARED_AT, 1) // 7623
            .bigIntValue(Attribute.BEFORE_COMMITTED_AT, 1) // 7624
            .build(); // 7625
    storage.put(put); // 7626

    if (coordinatorState == null) { // 7628
      return ongoingTxId; // 7629
    } // 7630

    switch (commitType) { // 7632
      case NORMAL_COMMIT: // 7633
        Coordinator.State state = new Coordinator.State(ANY_ID_2, coordinatorState); // 7634
        coordinator.putState(state); // 7635
        break; // 7636
      case GROUP_COMMIT: // 7637
        Keys<String, String, String> keys = keyManipulator.keysFromFullKey(ongoingTxId); // 7638
        coordinator.putStateForGroupCommit( // 7639
            keys.parentKey, // 7640
            Collections.singletonList(keys.fullKey), // 7641
            coordinatorState, // 7642
            System.currentTimeMillis()); // 7643
        break; // 7644
      case DELAYED_GROUP_COMMIT: // 7645
        coordinator.putState(new Coordinator.State(ongoingTxId, coordinatorState)); // 7646
        break; // 7647
    } // 7648

    return ongoingTxId; // 7650
  } // 7651

  private Get prepareGet(int id, int type, String namespace, String table) { // 7653
    Key partitionKey = Key.ofInt(ACCOUNT_ID, id); // 7654
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, type); // 7655
    return Get.newBuilder() // 7656
        .namespace(namespace) // 7657
        .table(table) // 7658
        .partitionKey(partitionKey) // 7659
        .clusteringKey(clusteringKey) // 7660
        .consistency(Consistency.LINEARIZABLE) // 7661
        .build(); // 7662
  } // 7663

  private List<Get> prepareGets(String namespace, String table) { // 7665
    List<Get> gets = new ArrayList<>(); // 7666
    IntStream.range(0, NUM_ACCOUNTS) // 7667
        .forEach( // 7668
            i -> // 7669
                IntStream.range(0, NUM_TYPES) // 7670
                    .forEach(j -> gets.add(prepareGet(i, j, namespace, table)))); // 7671
    return gets; // 7672
  } // 7673

  private Scan prepareScan(int id, int fromType, int toType, String namespace, String table) { // 7675
    Key partitionKey = Key.ofInt(ACCOUNT_ID, id); // 7676
    return Scan.newBuilder() // 7677
        .namespace(namespace) // 7678
        .table(table) // 7679
        .partitionKey(partitionKey) // 7680
        .consistency(Consistency.LINEARIZABLE) // 7681
        .start(Key.ofInt(ACCOUNT_TYPE, fromType)) // 7682
        .end(Key.ofInt(ACCOUNT_TYPE, toType)) // 7683
        .build(); // 7684
  } // 7685

  private Scan prepareScan(int id, String namespace, String table) { // 7687
    Key partitionKey = Key.ofInt(ACCOUNT_ID, id); // 7688
    return Scan.newBuilder() // 7689
        .namespace(namespace) // 7690
        .table(table) // 7691
        .partitionKey(partitionKey) // 7692
        .consistency(Consistency.LINEARIZABLE) // 7693
        .build(); // 7694
  } // 7695

  private Scan prepareScanWithIndex(String namespace, String table, int balance) { // 7697
    Key indexKey = Key.ofInt(BALANCE, balance); // 7698
    return Scan.newBuilder() // 7699
        .namespace(namespace) // 7700
        .table(table) // 7701
        .indexKey(indexKey) // 7702
        .consistency(Consistency.LINEARIZABLE) // 7703
        .build(); // 7704
  } // 7705

  private Scan prepareScanAll(String namespace, String table) { // 7707
    return Scan.newBuilder() // 7708
        .namespace(namespace) // 7709
        .table(table) // 7710
        .all() // 7711
        .consistency(Consistency.LINEARIZABLE) // 7712
        .build(); // 7713
  } // 7714

  private Put preparePut(int id, int type, String namespace, String table) { // 7716
    Key partitionKey = Key.ofInt(ACCOUNT_ID, id); // 7717
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, type); // 7718
    return Put.newBuilder() // 7719
        .namespace(namespace) // 7720
        .table(table) // 7721
        .partitionKey(partitionKey) // 7722
        .clusteringKey(clusteringKey) // 7723
        .consistency(Consistency.LINEARIZABLE) // 7724
        .build(); // 7725
  } // 7726

  private List<Put> preparePuts(String namespace, String table) { // 7728
    List<Put> puts = new ArrayList<>(); // 7729
    IntStream.range(0, NUM_ACCOUNTS) // 7730
        .forEach( // 7731
            i -> // 7732
                IntStream.range(0, NUM_TYPES) // 7733
                    .forEach(j -> puts.add(preparePut(i, j, namespace, table)))); // 7734
    return puts; // 7735
  } // 7736

  private Delete prepareDelete(int id, int type, String namespace, String table) { // 7738
    Key partitionKey = Key.ofInt(ACCOUNT_ID, id); // 7739
    Key clusteringKey = Key.ofInt(ACCOUNT_TYPE, type); // 7740
    return Delete.newBuilder() // 7741
        .namespace(namespace) // 7742
        .table(table) // 7743
        .partitionKey(partitionKey) // 7744
        .clusteringKey(clusteringKey) // 7745
        .consistency(Consistency.LINEARIZABLE) // 7746
        .build(); // 7747
  } // 7748

  private List<Delete> prepareDeletes(String namespace, String table) { // 7750
    List<Delete> deletes = new ArrayList<>(); // 7751
    IntStream.range(0, NUM_ACCOUNTS) // 7752
        .forEach( // 7753
            i -> // 7754
                IntStream.range(0, NUM_TYPES) // 7755
                    .forEach(j -> deletes.add(prepareDelete(i, j, namespace, table)))); // 7756
    return deletes; // 7757
  } // 7758

  private int getBalance(Result result) { // 7760
    assertThat(result.contains(BALANCE)).isTrue(); // 7761
    return result.getInt(BALANCE); // 7762
  } // 7763

  private ConsensusCommitManager createConsensusCommitManager(Isolation isolation) { // 7765
    return createConsensusCommitManager(isolation, false); // 7766
  } // 7767

  private ConsensusCommitManager createConsensusCommitManager( // 7769
      Isolation isolation, boolean onePhaseCommitEnabled) { // 7770
    storage = spy(originalStorage); // 7771
    coordinator = spy(new Coordinator(storage, consensusCommitConfig)); // 7772
    TransactionTableMetadataManager tableMetadataManager = // 7773
        new TransactionTableMetadataManager(admin, -1); // 7774
    recovery = spy(new RecoveryHandler(storage, coordinator, tableMetadataManager)); // 7775
    recoveryExecutor = new RecoveryExecutor(coordinator, recovery, tableMetadataManager); // 7776
    groupCommitter = CoordinatorGroupCommitter.from(consensusCommitConfig).orElse(null); // 7777
    CrudHandler crud = // 7778
        new CrudHandler( // 7779
            storage, // 7780
            recoveryExecutor, // 7781
            tableMetadataManager, // 7782
            consensusCommitConfig.isIncludeMetadataEnabled(), // 7783
            parallelExecutor); // 7784
    commit = spy(createCommitHandler(tableMetadataManager, groupCommitter, onePhaseCommitEnabled)); // 7785
    return new ConsensusCommitManager( // 7786
        storage, // 7787
        admin, // 7788
        consensusCommitConfig, // 7789
        databaseConfig, // 7790
        coordinator, // 7791
        parallelExecutor, // 7792
        recoveryExecutor, // 7793
        crud, // 7794
        commit, // 7795
        isolation, // 7796
        groupCommitter); // 7797
  } // 7798

  private CommitHandler createCommitHandler( // 7800
      TransactionTableMetadataManager tableMetadataManager, // 7801
      @Nullable CoordinatorGroupCommitter groupCommitter, // 7802
      boolean onePhaseCommitEnabled) { // 7803
    MutationsGrouper mutationsGrouper = new MutationsGrouper(new StorageInfoProvider(admin)); // 7804
    if (groupCommitter != null) { // 7805
      return new CommitHandlerWithGroupCommit( // 7806
          storage, // 7807
          coordinator, // 7808
          tableMetadataManager, // 7809
          parallelExecutor, // 7810
          mutationsGrouper, // 7811
          true, // 7812
          false, // 7813
          groupCommitter); // 7814
    } else { // 7815
      return new CommitHandler( // 7816
          storage, // 7817
          coordinator, // 7818
          tableMetadataManager, // 7819
          parallelExecutor, // 7820
          mutationsGrouper, // 7821
          true, // 7822
          onePhaseCommitEnabled); // 7823
    } // 7824
  } // 7825

  private DistributedTransaction begin(ConsensusCommitManager manager, boolean readOnly) { // 7827
    if (readOnly) { // 7828
      return manager.beginReadOnly(); // 7829
    } else { // 7830
      return manager.begin(); // 7831
    } // 7832
  } // 7833

  private void waitForRecoveryCompletion(DistributedTransaction transaction) throws CrudException { // 7835
    if (transaction instanceof DecoratedDistributedTransaction) { // 7836
      transaction = ((DecoratedDistributedTransaction) transaction).getOriginalTransaction(); // 7837
    } // 7838
    assert transaction instanceof ConsensusCommit; // 7839

    ((ConsensusCommit) transaction).waitForRecoveryCompletion(); // 7841
  } // 7842

  private boolean isGroupCommitEnabled() { // 7844
    return consensusCommitConfig.isCoordinatorGroupCommitEnabled(); // 7845
  } // 7846

  static Stream<Arguments> isolationAndReadOnlyMode() { // 7848
    return Arrays.stream(Isolation.values()) // 7849
        .flatMap( // 7850
            isolation -> Stream.of(false, true).map(readOnly -> Arguments.of(isolation, readOnly))); // 7851
  } // 7852

  static Stream<Arguments> isolationAndCommitType() { // 7854
    return Arrays.stream(Isolation.values()) // 7855
        .flatMap( // 7856
            isolation -> // 7857
                Arrays.stream(CommitType.values()) // 7858
                    .map(commitType -> Arguments.of(isolation, commitType))); // 7859
  } // 7860

  static Stream<Arguments> isolationAndReadOnlyModeAndCommitType() { // 7862
    return Arrays.stream(Isolation.values()) // 7863
        .flatMap( // 7864
            isolation -> // 7865
                Stream.of(false, true) // 7866
                    .flatMap( // 7867
                        readOnly -> // 7868
                            Arrays.stream(CommitType.values()) // 7869
                                .map(commitType -> Arguments.of(isolation, readOnly, commitType)))); // 7870
  } // 7871

  static Stream<Arguments> isolationAndOnePhaseCommitEnabled() { // 7873
    return Arrays.stream(Isolation.values()) // 7874
        .flatMap( // 7875
            isolation -> // 7876
                Stream.of(false, true) // 7877
                    .map(onePhaseCommitEnabled -> Arguments.of(isolation, onePhaseCommitEnabled))); // 7878
  } // 7879

  enum CommitType { // 7881
    NORMAL_COMMIT, // 7882
    GROUP_COMMIT, // 7883
    DELAYED_GROUP_COMMIT // 7884
  } // 7885
} // 7886
