package com.scalar.db.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.DataType;
import com.scalar.db.io.Key;
import com.scalar.db.service.StorageFactory;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public abstract class DistributedStorageJapaneseIntegrationTestBase { // 用于测试分布式存储对日语字符（包括全角和半角）支持能力的抽象集成测试基类，验证存储系统能够正确处理日文平假名、片假名、半角假名等字符的读写操作
  private static final Logger logger =
      LoggerFactory.getLogger(DistributedStorageJapaneseIntegrationTestBase.class); // 日志记录器，用于记录测试过程中的警告和错误信息

  private static final String TEST_NAME = "storage_jp"; // 测试名称标识符，用于区分不同的测试配置
  private static final String NAMESPACE = "int_test_" + TEST_NAME; // 测试使用的命名空间名称，格式为"int_test_storage_jp"，用于隔离测试数据
  private static final String TABLE = "test_table"; // 测试使用的表名，用于存储日语字符测试数据
  private static final String COL_NAME1 = "c1"; // 第一列名称，作为分区键使用，存储日语字符
  private static final String COL_NAME2 = "c2"; // 第二列名称，作为聚类键使用，存储日语字符
  private static final String COL_NAME3 = "c3"; // 第三列名称，作为普通列使用，存储日语字符

  private DistributedStorage storage; // 分布式存储接口实例，用于执行数据的增删改查操作
  private DistributedStorageAdmin admin; // 分布式存储管理接口实例，用于执行命名空间和表的创建、删除等管理操作
  private String namespace; // 当前测试使用的命名空间名称，可通过getNamespace()方法自定义

  @BeforeAll
  public void beforeAll() throws Exception { // 在所有测试方法执行前初始化测试环境，包括创建存储工厂、管理接口、命名空间、表和存储接口
    StorageFactory factory = StorageFactory.create(getProperties(TEST_NAME)); // 根据测试属性配置创建存储工厂，用于生成存储和管理接口实例
    admin = factory.getStorageAdmin(); // 从工厂获取存储管理接口，用于执行DDL操作（创建/删除命名空间和表）
    namespace = getNamespace(); // 获取当前测试使用的命名空间名称，默认为NAMESPACE常量值
    createTable(); // 创建测试所需的命名空间和表结构
    storage = factory.getStorage(); // 从工厂获取存储接口，用于执行DML操作（增删改查）
  }

  protected abstract Properties getProperties(String testName); // 抽象方法，由子类实现，返回测试所需的配置属性（如数据库连接信息、存储类型等），testName参数用于区分不同测试的配置

  protected String getNamespace() { // 返回当前测试使用的命名空间名称，子类可以重写此方法来自定义命名空间
    return NAMESPACE; // 返回默认的命名空间名称"int_test_storage_jp"
  }

  private void createTable() throws ExecutionException { // 创建测试所需的命名空间和表结构，包括三个TEXT类型的列，其中c1为分区键，c2为聚类键
    Map<String, String> options = getCreationOptions(); // 获取创建表的选项配置，子类可以重写getCreationOptions()方法来指定额外的表属性
    admin.createNamespace(namespace, true, options); // 创建命名空间，true表示如果命名空间已存在则忽略错误，options传入创建选项
    admin.createTable(
        namespace,
        TABLE,
        TableMetadata.newBuilder()
            .addColumn(COL_NAME1, DataType.TEXT) // 添加第一列c1，数据类型为TEXT，用于存储日语字符
            .addColumn(COL_NAME2, DataType.TEXT) // 添加第二列c2，数据类型为TEXT，用于存储日语字符
            .addColumn(COL_NAME3, DataType.TEXT) // 添加第三列c3，数据类型为TEXT，用于存储日语字符
            .addPartitionKey(COL_NAME1) // 设置c1列为分区键，用于数据分片
            .addClusteringKey(COL_NAME2) // 设置c2列为聚类键，用于同一分区内的数据排序
            .build(),
        true,
        options); // 创建表，true表示如果表已存在则忽略错误，options传入创建选项
  }

  protected Map<String, String> getCreationOptions() { // 返回创建表时的选项配置，子类可以重写此方法来指定额外的表属性（如复制因子、一致性级别等）
    return Collections.emptyMap(); // 默认返回空映射，表示不指定任何额外的创建选项
  }

  @BeforeEach
  public void setUp() throws Exception { // 在每个测试方法执行前清空表数据，确保每个测试在干净的数据环境中运行
    truncateTable(); // 清空测试表中的所有数据
  }

  private void truncateTable() throws ExecutionException { // 清空测试表中的所有数据，但不删除表结构
    admin.truncateTable(namespace, TABLE); // 调用管理接口的truncateTable方法清空指定命名空间和表中的所有数据
  }

  @AfterAll
  public void afterAll() throws Exception { // 在所有测试方法执行后清理测试环境，包括删除表、命名空间，关闭管理接口和存储接口
    try {
      dropTable(); // 尝试删除测试表和命名空间
    } catch (Exception e) {
      logger.warn("Failed to drop table", e); // 如果删除表失败，记录警告日志但不中断清理流程
    }

    try {
      if (admin != null) { // 检查管理接口是否已初始化
        admin.close(); // 关闭管理接口，释放相关资源
      }
    } catch (Exception e) {
      logger.warn("Failed to close admin", e); // 如果关闭管理接口失败，记录警告日志
    }

    try {
      if (storage != null) { // 检查存储接口是否已初始化
        storage.close(); // 关闭存储接口，释放相关资源
      }
    } catch (Exception e) {
      logger.warn("Failed to close storage", e); // 如果关闭存储接口失败，记录警告日志
    }
  }

  private void dropTable() throws ExecutionException { // 删除测试表和命名空间，清理测试数据
    admin.dropTable(namespace, TABLE); // 删除测试表
    admin.dropNamespace(namespace); // 删除测试命名空间
  }

  @Test
  public void operation_ShouldWorkProperly() throws ExecutionException, IOException { // 测试日语全角字符（平假名、片假名）的增删改查操作是否正常工作，验证存储系统对日语字符的支持能力
    // Arrange
    storage.put(
        Put.newBuilder()
            .namespace(namespace)
            .table(TABLE)
            .partitionKey(Key.ofText(COL_NAME1, "あああ")) // 插入第一条记录，分区键为平假名"あああ"
            .clusteringKey(Key.ofText(COL_NAME2, "あああ")) // 聚类键为平假名"あああ"
            .textValue(COL_NAME3, "アアア") // 值为片假名"アアア"
            .build()); // 构建Put操作并执行插入
    storage.put(
        Put.newBuilder()
            .namespace(namespace)
            .table(TABLE)
            .partitionKey(Key.ofText(COL_NAME1, "あああ")) // 插入第二条记录，分区键为平假名"あああ"（与第一条相同）
            .clusteringKey(Key.ofText(COL_NAME2, "いいい")) // 聚类键为平假名"いいい"
            .textValue(COL_NAME3, "イイイ") // 值为片假名"イイイ"
            .build()); // 构建Put操作并执行插入
    storage.put(
        Put.newBuilder()
            .namespace(namespace)
            .table(TABLE)
            .partitionKey(Key.ofText(COL_NAME1, "あああ")) // 插入第三条记录，分区键为平假名"あああ"（与前两条相同）
            .clusteringKey(Key.ofText(COL_NAME2, "ううう")) // 聚类键为平假名"ううう"
            .textValue(COL_NAME3, "ウウウ") // 值为片假名"ウウウ"
            .build()); // 构建Put操作并执行插入
    storage.put(
        Put.newBuilder()
            .namespace(namespace)
            .table(TABLE)
            .partitionKey(Key.ofText(COL_NAME1, "いいい")) // 插入第四条记录，分区键为平假名"いいい"（不同分区）
            .clusteringKey(Key.ofText(COL_NAME2, "あああ")) // 聚类键为平假名"あああ"
            .textValue(COL_NAME3, "アアア") // 值为片假名"アアア"
            .build()); // 构建Put操作并执行插入

    // Act Assert
    Optional<Result> result =
        storage.get(
            Get.newBuilder()
                .namespace(namespace)
                .table(TABLE)
                .partitionKey(Key.ofText(COL_NAME1, "あああ")) // 查询分区键为"あああ"、聚类键为"あああ"的记录
                .clusteringKey(Key.ofText(COL_NAME2, "あああ"))
                .build()); // 构建Get操作并执行查询
    assertThat(result).isPresent(); // 断言查询结果存在
    assertThat(result.get().getText(COL_NAME1)).isEqualTo("あああ"); // 断言第一列值为"あああ"
    assertThat(result.get().getText(COL_NAME2)).isEqualTo("あああ"); // 断言第二列值为"あああ"
    assertThat(result.get().getText(COL_NAME3)).isEqualTo("アアア"); // 断言第三列值为"アアア"

    Scanner scanner =
        storage.scan(
            Scan.newBuilder()
                .namespace(namespace)
                .table(TABLE)
                .partitionKey(Key.ofText(COL_NAME1, "あああ")) // 扫描分区键为"あああ"的所有记录
                .build()); // 构建Scan操作并执行扫描
    List<Result> results = scanner.all(); // 获取扫描结果列表
    assertThat(results).hasSize(3); // 断言扫描结果包含3条记录
    assertThat(results.get(0).getText(COL_NAME1)).isEqualTo("あああ"); // 断言第一条记录的第一列值为"あああ"
    assertThat(results.get(0).getText(COL_NAME2)).isEqualTo("あああ"); // 断言第一条记录的第二列值为"あああ"
    assertThat(results.get(0).getText(COL_NAME3)).isEqualTo("アアア"); // 断言第一条记录的第三列值为"アアア"
    assertThat(results.get(1).getText(COL_NAME1)).isEqualTo("あああ"); // 断言第二条记录的第一列值为"あああ"
    assertThat(results.get(1).getText(COL_NAME2)).isEqualTo("いいい"); // 断言第二条记录的第二列值为"いいい"
    assertThat(results.get(1).getText(COL_NAME3)).isEqualTo("イイイ"); // 断言第二条记录的第三列值为"イイイ"
    assertThat(results.get(2).getText(COL_NAME1)).isEqualTo("あああ"); // 断言第三条记录的第一列值为"あああ"
    assertThat(results.get(2).getText(COL_NAME2)).isEqualTo("ううう"); // 断言第三条记录的第二列值为"ううう"
    assertThat(results.get(2).getText(COL_NAME3)).isEqualTo("ウウウ"); // 断言第三条记录的第三列值为"ウウウ"
    scanner.close(); // 关闭扫描器，释放资源

    Delete delete =
        Delete.newBuilder()
            .namespace(namespace)
            .table(TABLE)
            .partitionKey(Key.ofText(COL_NAME1, "あああ")) // 删除分区键为"あああ"、聚类键为"あああ"的记录
            .clusteringKey(Key.ofText(COL_NAME2, "あああ"))
            .build(); // 构建Delete操作
    storage.delete(delete); // 执行删除操作
    result =
        storage.get(
            Get.newBuilder()
                .namespace(namespace)
                .table(TABLE)
                .partitionKey(Key.ofText(COL_NAME1, "あああ")) // 再次查询分区键为"あああ"、聚类键为"あああ"的记录
                .clusteringKey(Key.ofText(COL_NAME2, "あああ"))
                .build()); // 构建Get操作并执行查询
    assertThat(result).isEmpty(); // 断言查询结果为空，验证删除成功
  }

  @Test
  public void operation_WithHankaku_ShouldWorkProperly() throws ExecutionException, IOException { // 测试日语半角字符（半角假名、全角数字）的增删改查操作是否正常工作，验证存储系统对半角日语字符的支持能力
    // Arrange
    storage.put(
        Put.newBuilder()
            .namespace(namespace)
            .table(TABLE)
            .partitionKey(Key.ofText(COL_NAME1, "ｱｱｱ")) // 插入第一条记录，分区键为半角假名"ｱｱｱ"
            .clusteringKey(Key.ofText(COL_NAME2, "ｱｱｱ")) // 聚类键为半角假名"ｱｱｱ"
            .textValue(COL_NAME3, "１１１") // 值为全角数字"１１１"
            .build()); // 构建Put操作并执行插入
    storage.put(
        Put.newBuilder()
            .namespace(namespace)
            .table(TABLE)
            .partitionKey(Key.ofText(COL_NAME1, "ｱｱｱ")) // 插入第二条记录，分区键为半角假名"ｱｱｱ"（与第一条相同）
            .clusteringKey(Key.ofText(COL_NAME2, "ｲｲｲ")) // 聚类键为半角假名"ｲｲｲ"
            .textValue(COL_NAME3, "２２２") // 值为全角数字"２２２"
            .build()); // 构建Put操作并执行插入
    storage.put(
        Put.newBuilder()
            .namespace(namespace)
            .table(TABLE)
            .partitionKey(Key.ofText(COL_NAME1, "ｱｱｱ")) // 插入第三条记录，分区键为半角假名"ｱｱｱ"（与前两条相同）
            .clusteringKey(Key.ofText(COL_NAME2, "ｳｳｳ")) // 聚类键为半角假名"ｳｳｳ"
            .textValue(COL_NAME3, "３３３") // 值为全角数字"３３３"
            .build()); // 构建Put操作并执行插入
    storage.put(
        Put.newBuilder()
            .namespace(namespace)
            .table(TABLE)
            .partitionKey(Key.ofText(COL_NAME1, "ｲｲｲ")) // 插入第四条记录，分区键为半角假名"ｲｲｲ"（不同分区）
            .clusteringKey(Key.ofText(COL_NAME2, "ｱｱｱ")) // 聚类键为半角假名"ｱｱｱ"
            .textValue(COL_NAME3, "１１１") // 值为全角数字"１１１"
            .build()); // 构建Put操作并执行插入

    // Act Assert
    Optional<Result> result =
        storage.get(
            Get.newBuilder()
                .namespace(namespace)
                .table(TABLE)
                .partitionKey(Key.ofText(COL_NAME1, "ｱｱｱ")) // 查询分区键为"ｱｱｱ"、聚类键为"ｱｱｱ"的记录
                .clusteringKey(Key.ofText(COL_NAME2, "ｱｱｱ"))
                .build()); // 构建Get操作并执行查询
    assertThat(result).isPresent(); // 断言查询结果存在
    assertThat(result.get().getText(COL_NAME1)).isEqualTo("ｱｱｱ"); // 断言第一列值为"ｱｱｱ"
    assertThat(result.get().getText(COL_NAME2)).isEqualTo("ｱｱｱ"); // 断言第二列值为"ｱｱｱ"
    assertThat(result.get().getText(COL_NAME3)).isEqualTo("１１１"); // 断言第三列值为"１１１"

    Scanner scanner =
        storage.scan(
            Scan.newBuilder()
                .namespace(namespace)
                .table(TABLE)
                .partitionKey(Key.ofText(COL_NAME1, "ｱｱｱ")) // 扫描分区键为"ｱｱｱ"的所有记录
                .build()); // 构建Scan操作并执行扫描
    List<Result> results = scanner.all(); // 获取扫描结果列表
    assertThat(results).hasSize(3); // 断言扫描结果包含3条记录
    assertThat(results.get(0).getText(COL_NAME1)).isEqualTo("ｱｱｱ"); // 断言第一条记录的第一列值为"ｱｱｱ"
    assertThat(results.get(0).getText(COL_NAME2)).isEqualTo("ｱｱｱ"); // 断言第一条记录的第二列值为"ｱｱｱ"
    assertThat(results.get(0).getText(COL_NAME3)).isEqualTo("１１１"); // 断言第一条记录的第三列值为"１１１"
    assertThat(results.get(1).getText(COL_NAME1)).isEqualTo("ｱｱｱ"); // 断言第二条记录的第一列值为"ｱｱｱ"
    assertThat(results.get(1).getText(COL_NAME2)).isEqualTo("ｲｲｲ"); // 断言第二条记录的第二列值为"ｲｲｲ"
    assertThat(results.get(1).getText(COL_NAME3)).isEqualTo("２２２"); // 断言第二条记录的第三列值为"２２２"
    assertThat(results.get(2).getText(COL_NAME1)).isEqualTo("ｱｱｱ"); // 断言第三条记录的第一列值为"ｱｱｱ"
    assertThat(results.get(2).getText(COL_NAME2)).isEqualTo("ｳｳｳ"); // 断言第三条记录的第二列值为"ｳｳｳ"
    assertThat(results.get(2).getText(COL_NAME3)).isEqualTo("３３３"); // 断言第三条记录的第三列值为"３３３"
    scanner.close(); // 关闭扫描器，释放资源

    Delete delete =
        Delete.newBuilder()
            .namespace(namespace)
            .table(TABLE)
            .partitionKey(Key.ofText(COL_NAME1, "ｱｱｱ")) // 删除分区键为"ｱｱｱ"、聚类键为"ｱｱｱ"的记录
            .clusteringKey(Key.ofText(COL_NAME2, "ｱｱｱ"))
            .build(); // 构建Delete操作
    storage.delete(delete); // 执行删除操作
    result =
        storage.get(
            Get.newBuilder()
                .namespace(namespace)
                .table(TABLE)
                .partitionKey(Key.ofText(COL_NAME1, "ｱｱｱ")) // 再次查询分区键为"ｱｱｱ"、聚类键为"ｱｱｱ"的记录
                .clusteringKey(Key.ofText(COL_NAME2, "ｱｱｱ"))
                .build()); // 构建Get操作并执行查询
    assertThat(result).isEmpty(); // 断言查询结果为空，验证删除成功
  }
}