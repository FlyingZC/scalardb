package com.scalar.db.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.DataType;
import com.scalar.db.io.Key;
import com.scalar.db.service.StorageFactory;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@TestInstance(TestInstance.Lifecycle.PER_CLASS) // 设置测试实例生命周期为PER_CLASS,表示每个测试类只创建一个实例,用于在所有测试方法间共享状态
public abstract class DistributedStorageMutationAtomicityUnitIntegrationTestBase { // 分布式存储变更原子性单元集成测试基类,用于测试不同存储后端在不同原子性单元级别下的行为表现
  protected static final Logger logger = // 日志记录器,用于记录测试过程中的重要信息和异常
      LoggerFactory.getLogger(DistributedStorageMutationAtomicityUnitIntegrationTestBase.class); // 通过工厂方法获取当前类的日志记录器实例

  protected static final String TEST_NAME = "storage_mau"; // 测试名称常量,用于生成唯一的命名空间和表名,避免测试冲突
  protected static final String NAMESPACE1 = "int_test_" + TEST_NAME + "1"; // 第一个测试命名空间名称,用于跨表级别的原子性测试
  protected static final String NAMESPACE2 = "int_test_" + TEST_NAME + "2"; // 第二个测试命名空间名称,用于跨命名空间级别的原子性测试
  protected static final String NAMESPACE3 = "int_test_" + TEST_NAME + "3"; // 第三个测试命名空间名称,用于跨存储级别的原子性测试
  protected static final String TABLE1 = "test_table1"; // 第一个测试表名称,用于跨记录和跨分区级别的原子性测试
  protected static final String TABLE2 = "test_table2"; // 第二个测试表名称,用于跨表级别的原子性测试
  protected static final String COL_NAME1 = "c1"; // 第一列名称,定义为分区键列,类型为INT
  protected static final String COL_NAME2 = "c2"; // 第二列名称,定义为聚类键列,类型为INT
  protected static final String COL_NAME3 = "c3"; // 第三列名称,定义为普通列,类型为INT,用于存储测试数据
  protected static final String COL_NAME4 = "c4"; // 第四列名称,定义为普通列,类型为INT,用于存储测试数据
  protected static final TableMetadata TABLE_METADATA = // 表元数据常量,定义测试表的结构,包含4个INT类型列,其中c1为分区键,c2为聚类键
      TableMetadata.newBuilder() // 使用建造者模式创建表元数据对象
          .addColumn(COL_NAME1, DataType.INT) // 添加第一列c1,数据类型为INT
          .addColumn(COL_NAME2, DataType.INT) // 添加第二列c2,数据类型为INT
          .addColumn(COL_NAME3, DataType.INT) // 添加第三列c3,数据类型为INT
          .addColumn(COL_NAME4, DataType.INT) // 添加第四列c4,数据类型为INT
          .addPartitionKey(COL_NAME1) // 设置c1列为分区键,用于数据分片
          .addClusteringKey(COL_NAME2) // 设置c2列为聚类键,用于同一分区内数据排序
          .build(); // 构建表元数据对象

  protected DistributedStorage storage; // 分布式存储实例,用于执行数据读写操作,在测试中会被具体存储实现类初始化
  protected DistributedStorageAdmin admin; // 分布式存储管理实例,用于执行表和命名空间的创建、删除等管理操作
  protected String namespace1; // 第一个命名空间变量,存储实际的命名空间名称,在测试开始时初始化
  protected String namespace2; // 第二个命名空间变量,存储实际的命名空间名称,在测试开始时初始化
  protected String namespace3; // 第三个命名空间变量,存储实际的命名空间名称,在测试开始时初始化

  @BeforeAll // 在所有测试方法执行前只执行一次的初始化方法,用于创建测试环境
  public void beforeAll() throws Exception { // 测试前的初始化方法,负责创建存储实例、管理实例和测试表
    initialize(TEST_NAME); // 调用子类实现的初始化方法,允许子类在测试开始前执行额外的初始化逻辑
    StorageFactory factory = StorageFactory.create(getProperties(TEST_NAME)); // 使用测试配置属性创建存储工厂,用于生成存储和管理实例
    admin = factory.getStorageAdmin(); // 从工厂获取存储管理实例,用于创建和删除表及命名空间
    namespace1 = getNamespace1(); // 获取第一个命名空间的名称,用于后续测试
    namespace2 = getNamespace2(); // 获取第二个命名空间的名称,用于跨命名空间测试
    namespace3 = getNamespace3(); // 获取第三个命名空间的名称,用于跨存储测试
    createTables(); // 创建测试所需的命名空间和表结构
    storage = factory.getStorage(); // 从工厂获取存储实例,用于执行数据读写操作
  }

  protected void initialize(String testName) throws Exception {} // 初始化方法,子类可以重写此方法以执行特定的初始化逻辑,默认为空实现

  protected abstract Properties getProperties(String testName); // 抽象方法,要求子类实现并返回存储配置属性,用于创建存储工厂

  protected String getNamespace1() { // 获取第一个命名空间名称的方法
    return NAMESPACE1; // 返回预定义的第一个命名空间名称常量
  }

  protected String getNamespace2() { // 获取第二个命名空间名称的方法
    return NAMESPACE2; // 返回预定义的第二个命名空间名称常量
  }

  protected String getNamespace3() { // 获取第三个命名空间名称的方法
    return NAMESPACE3; // 返回预定义的第三个命名空间名称常量
  }

  protected void createTables() throws ExecutionException { // 创建测试所需的命名空间和表的方法
    Map<String, String> options = getCreationOptions(); // 获取创建选项,子类可以重写此方法以提供特定的创建配置
    admin.createNamespace(namespace1, true, options); // 创建第一个命名空间,true表示如果已存在则忽略,options为创建选项
    admin.createNamespace(namespace2, true, options); // 创建第二个命名空间,用于跨命名空间测试
    admin.createNamespace(namespace3, true, options); // 创建第三个命名空间,用于跨存储测试
    admin.createTable(namespace1, TABLE1, TABLE_METADATA, true, options); // 在第一个命名空间中创建第一个测试表
    admin.createTable(namespace1, TABLE2, TABLE_METADATA, true, options); // 在第一个命名空间中创建第二个测试表,用于跨表测试
    admin.createTable(namespace2, TABLE1, TABLE_METADATA, true, options); // 在第二个命名空间中创建第一个测试表
    admin.createTable(namespace3, TABLE1, TABLE_METADATA, true, options); // 在第三个命名空间中创建第一个测试表
  }

  protected Map<String, String> getCreationOptions() { // 获取创建选项的方法,子类可以重写以提供特定的创建配置
    return Collections.emptyMap(); // 返回空的选项映射,表示使用默认配置创建命名空间和表
  }

  @BeforeEach // 在每个测试方法执行前都执行一次的设置方法
  public void setUp() throws Exception { // 测试方法执行前的设置方法,用于清理测试数据
    truncateTable(); // 清空所有测试表的数据,确保每个测试在干净的状态下运行
  }

  protected void truncateTable() throws ExecutionException { // 清空测试表数据的方法
    admin.truncateTable(namespace1, TABLE1); // 清空第一个命名空间的第一个测试表的所有数据
    admin.truncateTable(namespace1, TABLE2); // 清空第一个命名空间的第二个测试表的所有数据
    admin.truncateTable(namespace2, TABLE1); // 清空第二个命名空间的第一个测试表的所有数据
    admin.truncateTable(namespace3, TABLE1); // 清空第三个命名空间的第一个测试表的所有数据
  }

  @AfterAll // 在所有测试方法执行完毕后只执行一次的清理方法
  public void afterAll() throws Exception { // 测试后的清理方法,负责删除测试表和命名空间,关闭资源
    try { // 使用try-catch捕获异常,确保即使删除失败也能继续执行后续清理
      dropTable(); // 删除所有测试表和命名空间
    } catch (Exception e) { // 捕获删除过程中可能出现的异常
      logger.warn("Failed to drop table", e); // 记录警告日志,不中断测试流程
    }

    try { // 使用try-catch捕获异常,确保即使关闭失败也能继续执行后续清理
      if (admin != null) { // 检查管理实例是否不为空
        admin.close(); // 关闭存储管理实例,释放资源
      }
    } catch (Exception e) { // 捕获关闭过程中可能出现的异常
      logger.warn("Failed to close admin", e); // 记录警告日志,不中断测试流程
    }

    try { // 使用try-catch捕获异常,确保即使关闭失败也能继续执行后续清理
      if (storage != null) { // 检查存储实例是否不为空
        storage.close(); // 关闭存储实例,释放资源
      }
    } catch (Exception e) { // 捕获关闭过程中可能出现的异常
      logger.warn("Failed to close storage", e); // 记录警告日志,不中断测试流程
    }
  }

  protected void dropTable() throws ExecutionException { // 删除测试表和命名空间的方法
    admin.dropTable(namespace1, TABLE1); // 删除第一个命名空间的第一个测试表
    admin.dropTable(namespace1, TABLE2); // 删除第一个命名空间的第二个测试表
    admin.dropTable(namespace2, TABLE1); // 删除第二个命名空间的第一个测试表
    admin.dropTable(namespace3, TABLE1); // 删除第三个命名空间的第一个测试表
    admin.dropNamespace(namespace1); // 删除第一个命名空间
    admin.dropNamespace(namespace2); // 删除第二个命名空间
    admin.dropNamespace(namespace3); // 删除第三个命名空间
  }

  @Test // 标记为测试方法
  public void mutate_MutationsWithinRecordGiven_ShouldBehaveCorrectlyBaseOnMutationAtomicityUnit() // 测试方法:当给定同一记录内的多个变更操作时,应根据变更原子性单元正确执行
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段:创建测试数据
    Put put1 = // 创建第一个Put操作,用于更新记录的c3列
        Put.newBuilder() // 使用建造者模式创建Put对象
            .namespace(namespace1) // 设置命名空间为第一个测试命名空间
            .table(TABLE1) // 设置表名为第一个测试表
            .partitionKey(Key.ofInt(COL_NAME1, 0)) // 设置分区键,c1值为0
            .clusteringKey(Key.ofInt(COL_NAME2, 1)) // 设置聚类键,c2值为1
            .intValue(COL_NAME3, 1) // 设置c3列的值为1
            .build(); // 构建Put对象
    Put put2 = // 创建第二个Put操作,用于更新同一记录的c4列
        Put.newBuilder() // 使用建造者模式创建Put对象
            .namespace(namespace1) // 设置命名空间为第一个测试命名空间
            .table(TABLE1) // 设置表名为第一个测试表
            .partitionKey(Key.ofInt(COL_NAME1, 0)) // 设置分区键,c1值为0,与put1相同
            .clusteringKey(Key.ofInt(COL_NAME2, 1)) // 设置聚类键,c2值为1,与put1相同
            .intValue(COL_NAME4, 2) // 设置c4列的值为2
            .build(); // 构建Put对象

    // Act // 执行阶段:调用mutate方法执行批量变更操作
    Exception exception = // 捕获执行过程中可能抛出的异常
        Assertions.catchException(() -> storage.mutate(Arrays.asList(put1, put2))); // 执行批量变更,包含两个针对同一记录的Put操作

    // Assert // 断言阶段:验证执行结果
    assertThat(exception).doesNotThrowAnyException(); // 断言没有抛出异常,说明操作成功执行

    Optional<Result> result = // 查询变更后的记录
        storage.get( // 执行Get操作
            Get.newBuilder() // 使用建造者模式创建Get对象
                .namespace(namespace1) // 设置命名空间为第一个测试命名空间
                .table(TABLE1) // 设置表名为第一个测试表
                .partitionKey(Key.ofInt(COL_NAME1, 0)) // 设置分区键,c1值为0
                .clusteringKey(Key.ofInt(COL_NAME2, 1)) // 设置聚类键,c2值为1
                .build()); // 构建Get对象
    assertThat(result).isPresent(); // 断言查询结果存在,说明记录已创建
    assertThat(result.get().getInt(COL_NAME1)).isEqualTo(0); // 断言c1列的值为0
    assertThat(result.get().getInt(COL_NAME2)).isEqualTo(1); // 断言c2列的值为1
    assertThat(result.get().getInt(COL_NAME3)).isEqualTo(1); // 断言c3列的值为1,验证put1操作成功
    assertThat(result.get().getInt(COL_NAME4)).isEqualTo(2); // 断言c4列的值为2,验证put2操作成功
  }

  @Test // 标记为测试方法
  public void // 测试方法:当给定同一分区内的多个变更操作时,应根据变更原子性单元正确执行
      mutate_MutationsWithinPartitionGiven_ShouldBehaveCorrectlyBaseOnMutationAtomicityUnit()
          throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段:创建初始测试数据
    storage.put( // 插入一条初始记录
        Put.newBuilder() // 使用建造者模式创建Put对象
            .namespace(namespace1) // 设置命名空间为第一个测试命名空间
            .table(TABLE1) // 设置表名为第一个测试表
            .partitionKey(Key.ofInt(COL_NAME1, 0)) // 设置分区键,c1值为0
            .clusteringKey(Key.ofInt(COL_NAME2, 3)) // 设置聚类键,c2值为3
            .intValue(COL_NAME3, 3) // 设置c3列的值为3
            .build()); // 构建Put对象

    Put put1 = // 创建第一个Put操作,用于在同一分区内插入新记录
        Put.newBuilder() // 使用建造者模式创建Put对象
            .namespace(namespace1) // 设置命名空间为第一个测试命名空间
            .table(TABLE1) // 设置表名为第一个测试表
            .partitionKey(Key.ofInt(COL_NAME1, 0)) // 设置分区键,c1值为0,与初始记录在同一分区
            .clusteringKey(Key.ofInt(COL_NAME2, 1)) // 设置聚类键,c2值为1
            .intValue(COL_NAME3, 1) // 设置c3列的值为1
            .build(); // 构建Put对象
    Put put2 = // 创建第二个Put操作,用于在同一分区内插入另一条新记录
        Put.newBuilder() // 使用建造者模式创建Put对象
            .namespace(namespace1) // 设置命名空间为第一个测试命名空间
            .table(TABLE1) // 设置表名为第一个测试表
            .partitionKey(Key.ofInt(COL_NAME1, 0)) // 设置分区键,c1值为0,与put1在同一分区
            .clusteringKey(Key.ofInt(COL_NAME2, 2)) // 设置聚类键,c2值为2
            .intValue(COL_NAME3, 2) // 设置c3列的值为2
            .build(); // 构建Put对象
    Delete delete = // 创建Delete操作,用于删除同一分区内的一条记录
        Delete.newBuilder() // 使用建造者模式创建Delete对象
            .namespace(namespace1) // 设置命名空间为第一个测试命名空间
            .table(TABLE1) // 设置表名为第一个测试表
            .partitionKey(Key.ofInt(COL_NAME1, 0)) // 设置分区键,c1值为0,与put1和put2在同一分区
            .clusteringKey(Key.ofInt(COL_NAME2, 3)) // 设置聚类键,c2值为3,指向初始记录
            .build(); // 构建Delete对象

    // Act // 执行阶段:调用mutate方法执行批量变更操作
    Exception exception = // 捕获执行过程中可能抛出的异常
        Assertions.catchException(() -> storage.mutate(Arrays.asList(put1, put2, delete))); // 执行批量变更,包含两个Put和一个Delete操作,都针对同一分区内的不同记录

    // Assert // 断言阶段:根据存储的原子性单元验证执行结果
    StorageInfo storageInfo = admin.getStorageInfo(namespace1); // 获取存储信息,包含原子性单元配置
    switch (storageInfo.getMutationAtomicityUnit()) { // 根据原子性单元类型进行不同的断言
      case RECORD: // 如果原子性单元为RECORD(记录级别)
        assertThat(exception).isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常,因为跨记录操作不被允许
        break; // 跳出switch语句
      case PARTITION: // 如果原子性单元为PARTITION(分区级别)
      case TABLE: // 如果原子性单元为TABLE(表级别)
      case NAMESPACE: // 如果原子性单元为NAMESPACE(命名空间级别)
      case STORAGE: // 如果原子性单元为STORAGE(存储级别)
        assertThat(exception).doesNotThrowAnyException(); // 断言没有抛出异常,说明跨分区操作被允许

        Optional<Result> result1 = // 查询put1插入的记录
            storage.get( // 执行Get操作
                Get.newBuilder() // 使用建造者模式创建Get对象
                    .namespace(namespace1) // 设置命名空间为第一个测试命名空间
                    .table(TABLE1) // 设置表名为第一个测试表
                    .partitionKey(Key.ofInt(COL_NAME1, 0)) // 设置分区键,c1值为0
                    .clusteringKey(Key.ofInt(COL_NAME2, 1)) // 设置聚类键,c2值为1
                    .build()); // 构建Get对象
        assertThat(result1).isPresent(); // 断言查询结果存在,说明put1操作成功
        assertThat(result1.get().getInt(COL_NAME1)).isEqualTo(0); // 断言c1列的值为0
        assertThat(result1.get().getInt(COL_NAME2)).isEqualTo(1); // 断言c2列的值为1
        assertThat(result1.get().getInt(COL_NAME3)).isEqualTo(1); // 断言c3列的值为1,验证put1操作成功

        Optional<Result> result2 = // 查询put2插入的记录
            storage.get( // 执行Get操作
                Get.newBuilder() // 使用建造者模式创建Get对象
                    .namespace(namespace1) // 设置命名空间为第一个测试命名空间
                    .table(TABLE1) // 设置表名为第一个测试表
                    .partitionKey(Key.ofInt(COL_NAME1, 0)) // 设置分区键,c1值为0
                    .clusteringKey(Key.ofInt(COL_NAME2, 2)) // 设置聚类键,c2值为2
                    .build()); // 构建Get对象
        assertThat(result2).isPresent(); // 断言查询结果存在,说明put2操作成功
        assertThat(result2.get().getInt(COL_NAME1)).isEqualTo(0); // 断言c1列的值为0
        assertThat(result2.get().getInt(COL_NAME2)).isEqualTo(2); // 断言c2列的值为2
        assertThat(result2.get().getInt(COL_NAME3)).isEqualTo(2); // 断言c3列的值为2,验证put2操作成功

        Optional<Result> result3 = // 查询delete删除的记录
            storage.get( // 执行Get操作
                Get.newBuilder() // 使用建造者模式创建Get对象
                    .namespace(namespace1) // 设置命名空间为第一个测试命名空间
                    .table(TABLE1) // 设置表名为第一个测试表
                    .partitionKey(Key.ofInt(COL_NAME1, 0)) // 设置分区键,c1值为0
                    .clusteringKey(Key.ofInt(COL_NAME2, 3)) // 设置聚类键,c2值为3
                    .build()); // 构建Get对象
        assertThat(result3).isEmpty(); // 断言查询结果为空,说明delete操作成功删除了记录
        break; // 跳出switch语句
      default: // 如果遇到未知的原子性单元类型
        throw new AssertionError(); // 抛出断言错误,表示测试配置有问题
    }
  }

  @Test // 标记为测试方法
  public void mutate_MutationsWithinTableGiven_ShouldBehaveCorrectlyBaseOnMutationAtomicityUnit() // 测试方法:当给定同一表内不同分区的多个变更操作时,应根据变更原子性单元正确执行
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段:创建初始测试数据
    storage.put( // 插入一条初始记录
        Put.newBuilder() // 使用建造者模式创建Put对象
            .namespace(namespace1) // 设置命名空间为第一个测试命名空间
            .table(TABLE1) // 设置表名为第一个测试表
            .partitionKey(Key.ofInt(COL_NAME1, 2)) // 设置分区键,c1值为2
            .clusteringKey(Key.ofInt(COL_NAME2, 3)) // 设置聚类键,c2值为3
            .intValue(COL_NAME3, 3) // 设置c3列的值为3
            .build()); // 构建Put对象

    Put put1 = // 创建第一个Put操作,用于在同一表内插入新记录
        Put.newBuilder() // 使用建造者模式创建Put对象
            .namespace(namespace1) // 设置命名空间为第一个测试命名空间
            .table(TABLE1) // 设置表名为第一个测试表
            .partitionKey(Key.ofInt(COL_NAME1, 0)) // 设置分区键,c1值为0,与初始记录在不同分区
            .clusteringKey(Key.ofInt(COL_NAME2, 1)) // 设置聚类键,c2值为1
            .intValue(COL_NAME3, 1) // 设置c3列的值为1
            .build(); // 构建Put对象
    Put put2 = // 创建第二个Put操作,用于在同一表内插入另一条新记录
        Put.newBuilder() // 使用建造者模式创建Put对象
            .namespace(namespace1) // 设置命名空间为第一个测试命名空间
            .table(TABLE1) // 设置表名为第一个测试表
            .partitionKey(Key.ofInt(COL_NAME1, 1)) // 设置分区键,c1值为1,与put1和初始记录都在不同分区
            .clusteringKey(Key.ofInt(COL_NAME2, 2)) // 设置聚类键,c2值为2
            .intValue(COL_NAME3, 2) // 设置c3列的值为2
            .build(); // 构建Put对象
    Delete delete = // 创建Delete操作,用于删除同一表内的一条记录
        Delete.newBuilder() // 使用建造者模式创建Delete对象
            .namespace(namespace1) // 设置命名空间为第一个测试命名空间
            .table(TABLE1) // 设置表名为第一个测试表
            .partitionKey(Key.ofInt(COL_NAME1, 2)) // 设置分区键,c1值为2,指向初始记录
            .clusteringKey(Key.ofInt(COL_NAME2, 3)) // 设置聚类键,c2值为3
            .build(); // 构建Delete对象

    // Act // 执行阶段:调用mutate方法执行批量变更操作
    Exception exception = // 捕获执行过程中可能抛出的异常
        Assertions.catchException(() -> storage.mutate(Arrays.asList(put1, put2, delete))); // 执行批量变更,包含两个Put和一个Delete操作,都针对同一表内不同分区的记录

    // Assert // 断言阶段:根据存储的原子性单元验证执行结果
    StorageInfo storageInfo = admin.getStorageInfo(namespace1); // 获取存储信息,包含原子性单元配置
    switch (storageInfo.getMutationAtomicityUnit()) { // 根据原子性单元类型进行不同的断言
      case RECORD: // 如果原子性单元为RECORD(记录级别)
      case PARTITION: // 如果原子性单元为PARTITION(分区级别)
        assertThat(exception).isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常,因为跨分区操作不被允许
        break; // 跳出switch语句
      case TABLE: // 如果原子性单元为TABLE(表级别)
      case NAMESPACE: // 如果原子性单元为NAMESPACE(命名空间级别)
      case STORAGE: // 如果原子性单元为STORAGE(存储级别)
        assertThat(exception).doesNotThrowAnyException(); // 断言没有抛出异常,说明跨表内分区操作被允许

        Optional<Result> result1 = // 查询put1插入的记录
            storage.get( // 执行Get操作
                Get.newBuilder() // 使用建造者模式创建Get对象
                    .namespace(namespace1) // 设置命名空间为第一个测试命名空间
                    .table(TABLE1) // 设置表名为第一个测试表
                    .partitionKey(Key.ofInt(COL_NAME1, 0)) // 设置分区键,c1值为0
                    .clusteringKey(Key.ofInt(COL_NAME2, 1)) // 设置聚类键,c2值为1
                    .build()); // 构建Get对象
        assertThat(result1).isPresent(); // 断言查询结果存在,说明put1操作成功
        assertThat(result1.get().getInt(COL_NAME1)).isEqualTo(0); // 断言c1列的值为0
        assertThat(result1.get().getInt(COL_NAME2)).isEqualTo(1); // 断言c2列的值为1
        assertThat(result1.get().getInt(COL_NAME3)).isEqualTo(1); // 断言c3列的值为1,验证put1操作成功

        Optional<Result> result2 = // 查询put2插入的记录
            storage.get( // 执行Get操作
                Get.newBuilder() // 使用建造者模式创建Get对象
                    .namespace(namespace1) // 设置命名空间为第一个测试命名空间
                    .table(TABLE1) // 设置表名为第一个测试表
                    .partitionKey(Key.ofInt(COL_NAME1, 1)) // 设置分区键,c1值为1
                    .clusteringKey(Key.ofInt(COL_NAME2, 2)) // 设置聚类键,c2值为2
                    .build()); // 构建Get对象
        assertThat(result2).isPresent(); // 断言查询结果存在,说明put2操作成功
        assertThat(result2.get().getInt(COL_NAME1)).isEqualTo(1); // 断言c1列的值为1
        assertThat(result2.get().getInt(COL_NAME2)).isEqualTo(2); // 断言c2列的值为2
        assertThat(result2.get().getInt(COL_NAME3)).isEqualTo(2); // 断言c3列的值为2,验证put2操作成功

        Optional<Result> result3 = // 查询delete删除的记录
            storage.get( // 执行Get操作
                Get.newBuilder() // 使用建造者模式创建Get对象
                    .namespace(namespace1) // 设置命名空间为第一个测试命名空间
                    .table(TABLE1) // 设置表名为第一个测试表
                    .partitionKey(Key.ofInt(COL_NAME1, 2)) // 设置分区键,c1值为2
                    .clusteringKey(Key.ofInt(COL_NAME2, 3)) // 设置聚类键,c2值为3
                    .build()); // 构建Get对象
        assertThat(result3).isEmpty(); // 断言查询结果为空,说明delete操作成功删除了记录
        break; // 跳出switch语句
      default: // 如果遇到未知的原子性单元类型
        throw new AssertionError(); // 抛出断言错误,表示测试配置有问题
    }
  }

  @Test // 标记为测试方法
  public void // 测试方法:当给定同一命名空间内不同表的多个变更操作时,应根据变更原子性单元正确执行
      mutate_MutationsWithinNamespaceGiven_ShouldBehaveCorrectlyBaseOnMutationAtomicityUnit()
          throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段:创建初始测试数据
    storage.put( // 插入一条初始记录
        Put.newBuilder() // 使用建造者模式创建Put对象
            .namespace(namespace1) // 设置命名空间为第一个测试命名空间
            .table(TABLE1) // 设置表名为第一个测试表
            .partitionKey(Key.ofInt(COL_NAME1, 2)) // 设置分区键,c1值为2
            .clusteringKey(Key.ofInt(COL_NAME2, 3)) // 设置聚类键,c2值为3
            .intValue(COL_NAME3, 3) // 设置c3列的值为3
            .build()); // 构建Put对象

    Put put1 = // 创建第一个Put操作,用于在同一命名空间的第一张表中插入新记录
        Put.newBuilder() // 使用建造者模式创建Put对象
            .namespace(namespace1) // 设置命名空间为第一个测试命名空间
            .table(TABLE1) // 设置表名为第一个测试表
            .partitionKey(Key.ofInt(COL_NAME1, 0)) // 设置分区键,c1值为0
            .clusteringKey(Key.ofInt(COL_NAME2, 1)) // 设置聚类键,c2值为1
            .intValue(COL_NAME3, 1) // 设置c3列的值为1
            .build(); // 构建Put对象
    Put put2 = // 创建第二个Put操作,用于在同一命名空间的第二张表中插入新记录
        Put.newBuilder() // 使用建造者模式创建Put对象
            .namespace(namespace1) // 设置命名空间为第一个测试命名空间
            .table(TABLE2) // 设置表名为第二个测试表,与put1在不同表
            .partitionKey(Key.ofInt(COL_NAME1, 1)) // 设置分区键,c1值为1
            .clusteringKey(Key.ofInt(COL_NAME2, 2)) // 设置聚类键,c2值为2
            .intValue(COL_NAME3, 2) // 设置c3列的值为2
            .build(); // 构建Put对象
    Delete delete = // 创建Delete操作,用于删除同一命名空间的第一张表中的一条记录
        Delete.newBuilder() // 使用建造者模式创建Delete对象
            .namespace(namespace1) // 设置命名空间为第一个测试命名空间
            .table(TABLE1) // 设置表名为第一个测试表
            .partitionKey(Key.ofInt(COL_NAME1, 2)) // 设置分区键,c1值为2,指向初始记录
            .clusteringKey(Key.ofInt(COL_NAME2, 3)) // 设置聚类键,c2值为3
            .build(); // 构建Delete对象

    // Act // 执行阶段:调用mutate方法执行批量变更操作
    Exception exception = // 捕获执行过程中可能抛出的异常
        Assertions.catchException(() -> storage.mutate(Arrays.asList(put1, put2, delete))); // 执行批量变更,包含两个Put和一个Delete操作,都针对同一命名空间内不同表的记录

    // Assert // 断言阶段:根据存储的原子性单元验证执行结果
    StorageInfo storageInfo = admin.getStorageInfo(namespace1); // 获取存储信息,包含原子性单元配置
    switch (storageInfo.getMutationAtomicityUnit()) { // 根据原子性单元类型进行不同的断言
      case RECORD: // 如果原子性单元为RECORD(记录级别)
      case PARTITION: // 如果原子性单元为PARTITION(分区级别)
      case TABLE: // 如果原子性单元为TABLE(表级别)
        assertThat(exception).isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常,因为跨表操作不被允许
        break; // 跳出switch语句
      case NAMESPACE: // 如果原子性单元为NAMESPACE(命名空间级别)
      case STORAGE: // 如果原子性单元为STORAGE(存储级别)
        assertThat(exception).doesNotThrowAnyException(); // 断言没有抛出异常,说明跨命名空间内表操作被允许

        Optional<Result> result1 = // 查询put1插入的记录
            storage.get( // 执行Get操作
                Get.newBuilder() // 使用建造者模式创建Get对象
                    .namespace(namespace1) // 设置命名空间为第一个测试命名空间
                    .table(TABLE1) // 设置表名为第一个测试表
                    .partitionKey(Key.ofInt(COL_NAME1, 0)) // 设置分区键,c1值为0
                    .clusteringKey(Key.ofInt(COL_NAME2, 1)) // 设置聚类键,c2值为1
                    .build()); // 构建Get对象
        assertThat(result1).isPresent(); // 断言查询结果存在,说明put1操作成功
        assertThat(result1.get().getInt(COL_NAME1)).isEqualTo(0); // 断言c1列的值为0
        assertThat(result1.get().getInt(COL_NAME2)).isEqualTo(1); // 断言c2列的值为1
        assertThat(result1.get().getInt(COL_NAME3)).isEqualTo(1); // 断言c3列的值为1,验证put1操作成功

        Optional<Result> result2 = // 查询put2插入的记录
            storage.get( // 执行Get操作
                Get.newBuilder() // 使用建造者模式创建Get对象
                    .namespace(namespace1) // 设置命名空间为第一个测试命名空间
                    .table(TABLE2) // 设置表名为第二个测试表
                    .partitionKey(Key.ofInt(COL_NAME1, 1)) // 设置分区键,c1值为1
                    .clusteringKey(Key.ofInt(COL_NAME2, 2)) // 设置聚类键,c2值为2
                    .build()); // 构建Get对象
        assertThat(result2).isPresent(); // 断言查询结果存在,说明put2操作成功
        assertThat(result2.get().getInt(COL_NAME1)).isEqualTo(1); // 断言c1列的值为1
        assertThat(result2.get().getInt(COL_NAME2)).isEqualTo(2); // 断言c2列的值为2
        assertThat(result2.get().getInt(COL_NAME3)).isEqualTo(2); // 断言c3列的值为2,验证put2操作成功

        Optional<Result> result3 = // 查询delete删除的记录
            storage.get( // 执行Get操作
                Get.newBuilder() // 使用建造者模式创建Get对象
                    .namespace(namespace1) // 设置命名空间为第一个测试命名空间
                    .table(TABLE1) // 设置表名为第一个测试表
                    .partitionKey(Key.ofInt(COL_NAME1, 2)) // 设置分区键,c1值为2
                    .clusteringKey(Key.ofInt(COL_NAME2, 3)) // 设置聚类键,c2值为3
                    .build()); // 构建Get对象
        assertThat(result3).isEmpty(); // 断言查询结果为空,说明delete操作成功删除了记录
        break; // 跳出switch语句
      default: // 如果遇到未知的原子性单元类型
        throw new AssertionError(); // 抛出断言错误,表示测试配置有问题
    }
  }

  @Test // 标记为测试方法
  public void mutate_MutationsWithinStorageGiven_ShouldBehaveCorrectlyBaseOnMutationAtomicityUnit() // 测试方法:当给定同一存储内不同命名空间的多个变更操作时,应根据变更原子性单元正确执行
      throws ExecutionException { // 可能抛出执行异常
    // Arrange // 准备阶段:创建初始测试数据
    storage.put( // 插入一条初始记录
        Put.newBuilder() // 使用建造者模式创建Put对象
            .namespace(namespace1) // 设置命名空间为第一个测试命名空间
            .table(TABLE1) // 设置表名为第一个测试表
            .partitionKey(Key.ofInt(COL_NAME1, 2)) // 设置分区键,c1值为2
            .clusteringKey(Key.ofInt(COL_NAME2, 3)) // 设置聚类键,c2值为3
            .intValue(COL_NAME3, 3) // 设置c3列的值为3
            .build()); // 构建Put对象

    Put put1 = // 创建第一个Put操作,用于在第一个命名空间的第一张表中插入新记录
        Put.newBuilder() // 使用建造者模式创建Put对象
            .namespace(namespace1) // 设置命名空间为第一个测试命名空间
            .table(TABLE1) // 设置表名为第一个测试表
            .partitionKey(Key.ofInt(COL_NAME1, 0)) // 设置分区键,c1值为0
            .clusteringKey(Key.ofInt(COL_NAME2, 1)) // 设置聚类键,c2值为1
            .intValue(COL_NAME3, 1) // 设置c3列的值为1
            .build(); // 构建Put对象
    Put put2 = // 创建第二个Put操作,用于在第二个命名空间的第一张表中插入新记录
        Put.newBuilder() // 使用建造者模式创建Put对象
            .namespace(namespace2) // 设置命名空间为第二个测试命名空间,与put1在不同命名空间
            .table(TABLE1) // 设置表名为第一个测试表
            .partitionKey(Key.ofInt(COL_NAME1, 1)) // 设置分区键,c1值为1
            .clusteringKey(Key.ofInt(COL_NAME2, 2)) // 设置聚类键,c2值为2
            .intValue(COL_NAME3, 2) // 设置c3列的值为2
            .build(); // 构建Put对象
    Delete delete = // 创建Delete操作,用于删除第一个命名空间的第一张表中的一条记录
        Delete.newBuilder() // 使用建造者模式创建Delete对象
            .namespace(namespace1) // 设置命名空间为第一个测试命名空间
            .table(TABLE1) // 设置表名为第一个测试表
            .partitionKey(Key.ofInt(COL_NAME1, 2)) // 设置分区键,c1值为2,指向初始记录
            .clusteringKey(Key.ofInt(COL_NAME2, 3)) // 设置聚类键,c2值为3
            .build(); // 构建Delete对象

    // Act // 执行阶段:调用mutate方法执行批量变更操作
    Exception exception = // 捕获执行过程中可能抛出的异常
        Assertions.catchException(() -> storage.mutate(Arrays.asList(put1, put2, delete))); // 执行批量变更,包含两个Put和一个Delete操作,都针对同一存储内不同命名空间的记录

    // Assert // 断言阶段:根据存储的原子性单元验证执行结果
    StorageInfo storageInfo = admin.getStorageInfo(namespace1); // 获取存储信息,包含原子性单元配置
    switch (storageInfo.getMutationAtomicityUnit()) { // 根据原子性单元类型进行不同的断言
      case RECORD: // 如果原子性单元为RECORD(记录级别)
      case PARTITION: // 如果原子性单元为PARTITION(分区级别)
      case TABLE: // 如果原子性单元为TABLE(表级别)
      case NAMESPACE: // 如果原子性单元为NAMESPACE(命名空间级别)
        assertThat(exception).isInstanceOf(IllegalArgumentException.class); // 断言抛出IllegalArgumentException异常,因为跨命名空间操作不被允许
        break; // 跳出switch语句
      case STORAGE: // 如果原子性单元为STORAGE(存储级别)
        assertThat(exception).doesNotThrowAnyException(); // 断言没有抛出异常,说明跨存储内命名空间操作被允许

        Optional<Result> result1 = // 查询put1插入的记录
            storage.get( // 执行Get操作
                Get.newBuilder() // 使用建造者模式创建Get对象
                    .namespace(namespace1) // 设置命名空间为第一个测试命名空间
                    .table(TABLE1) // 设置表名为第一个测试表
                    .partitionKey(Key.ofInt(COL_NAME1, 0)) // 设置分区键,c1值为0
                    .clusteringKey(Key.ofInt(COL_NAME2, 1)) // 设置聚类键,c2值为1
                    .build()); // 构建Get对象
        assertThat(result1).isPresent(); // 断言查询结果存在,说明put1操作成功
        assertThat(result1.get().getInt(COL_NAME1)).isEqualTo(0); // 断言c1列的值为0
        assertThat(result1.get().getInt(COL_NAME2)).isEqualTo(1); // 断言c2列的值为1
        assertThat(result1.get().getInt(COL_NAME3)).isEqualTo(1); // 断言c3列的值为1,验证put1操作成功

        Optional<Result> result2 = // 查询put2插入的记录
            storage.get( // 执行Get操作
                Get.newBuilder() // 使用建造者模式创建Get对象
                    .namespace(namespace2) // 设置命名空间为第二个测试命名空间
                    .table(TABLE1) // 设置表名为第一个测试表
                    .partitionKey(Key.ofInt(COL_NAME1, 1)) // 设置分区键,c1值为1
                    .clusteringKey(Key.ofInt(COL_NAME2, 2)) // 设置聚类键,c2值为2
                    .build()); // 构建Get对象
        assertThat(result2).isPresent(); // 断言查询结果存在,说明put2操作成功
        assertThat(result2.get().getInt(COL_NAME1)).isEqualTo(1); // 断言c1列的值为1
        assertThat(result2.get().getInt(COL_NAME2)).isEqualTo(2); // 断言c2列的值为2
        assertThat(result2.get().getInt(COL_NAME3)).isEqualTo(2); // 断言c3列的值为2,验证put2操作成功

        Optional<Result> result3 = // 查询delete删除的记录
            storage.get( // 执行Get操作
                Get.newBuilder() // 使用建造者模式创建Get对象
                    .namespace(namespace1) // 设置命名空间为第一个测试命名空间
                    .table(TABLE1) // 设置表名为第一个测试表
                    .partitionKey(Key.ofInt(COL_NAME1, 2)) // 设置分区键,c1值为2
                    .clusteringKey(Key.ofInt(COL_NAME2, 3)) // 设置聚类键,c2值为3
                    .build()); // 构建Get对象
        assertThat(result3).isEmpty(); // 断言查询结果为空,说明delete操作成功删除了记录
        break; // 跳出switch语句
      default: // 如果遇到未知的原子性单元类型
        throw new AssertionError(); // 抛出断言错误,表示测试配置有问题
    }
  }
}
