package com.scalar.db.schemaloader; // SchemaLoader导入功能的集成测试基类包

import static org.assertj.core.api.Assertions.assertThat; // 导入断言库用于测试验证

import com.google.common.collect.ImmutableList; // 导入不可变列表工具类
import com.google.common.collect.ImmutableMap; // 导入不可变Map工具类
import com.google.gson.Gson; // 导入Gson用于JSON序列化和反序列化
import com.scalar.db.api.DistributedStorageAdmin; // 导入分布式存储管理接口
import com.scalar.db.api.DistributedTransactionAdmin; // 导入分布式事务管理接口
import com.scalar.db.api.TableMetadata; // 导入表元数据接口
import com.scalar.db.io.DataType; // 导入数据类型枚举
import com.scalar.db.service.StorageFactory; // 导入存储工厂类用于创建存储实例
import com.scalar.db.service.TransactionFactory; // 导入事务工厂类用于创建事务实例
import java.io.IOException; // 导入IO异常类
import java.io.OutputStream; // 导入输出流接口
import java.io.Writer; // 导入写入器接口
import java.nio.file.Files; // 导入文件操作工具类
import java.nio.file.Path; // 导入路径接口
import java.nio.file.Paths; // 导入路径工具类
import java.util.List; // 导入列表接口
import java.util.Map; // 导入Map接口
import java.util.Properties; // 导入属性类用于配置管理
import org.junit.jupiter.api.AfterAll; // 导入所有测试执行后的注解
import org.junit.jupiter.api.BeforeAll; // 导入所有测试执行前的注解
import org.junit.jupiter.api.BeforeEach; // 导入每个测试执行前的注解
import org.junit.jupiter.api.Test; // 导入测试方法注解
import org.junit.jupiter.api.TestInstance; // 导入测试实例生命周期注解
import org.slf4j.Logger; // 导入日志接口
import org.slf4j.LoggerFactory; // 导入日志工厂类

@TestInstance(TestInstance.Lifecycle.PER_CLASS) // 设置测试实例生命周期为每个测试类一个实例
public abstract class SchemaLoaderImportIntegrationTestBase { // SchemaLoader导入功能的集成测试抽象基类，提供通用的测试框架和工具方法
  private static final Logger logger = // 日志记录器，用于记录测试过程中的信息和警告
      LoggerFactory.getLogger(SchemaLoaderImportIntegrationTestBase.class);

  private static final String TEST_NAME = "schema_loader_import"; // 测试名称常量，用于生成唯一的命名空间和表名
  private static final Path CONFIG_FILE_PATH = Paths.get("config.properties").toAbsolutePath(); // 配置文件的绝对路径，用于存储数据库连接配置
  private static final Path IMPORT_SCHEMA_FILE_PATH = // 导入Schema文件的绝对路径，用于存储表结构的JSON定义
      Paths.get("import_schema.json").toAbsolutePath();

  private static final String NAMESPACE_BASE_NAME = "int_test_"; // 命名空间基础名称前缀，用于隔离测试环境
  protected static final String TABLE_1 = "test_table1"; // 第一个测试表的名称常量，在子类中可访问
  protected static final String TABLE_2 = "test_table2"; // 第二个测试表的名称常量，在子类中可访问

  private DistributedStorageAdmin storageAdmin; // 分布式存储管理器实例，用于执行非事务性的表和命名空间操作
  private DistributedTransactionAdmin transactionAdmin; // 分布式事务管理器实例，用于执行事务性的表和命名空间操作
  protected String namespace1; // 第一个测试命名空间名称，在子类中可访问
  protected String namespace2; // 第二个测试命名空间名称，在子类中可访问

  @BeforeAll // 在所有测试方法执行前运行一次，用于初始化测试环境
  public void beforeAll() throws Exception { // 测试前的初始化方法，创建命名空间、配置文件和管理器实例
    String testName = getTestName(); // 获取当前测试的名称，用于生成唯一的命名空间
    initialize(testName); // 调用子类实现的初始化方法，允许子类执行特定的初始化逻辑
    namespace1 = getNamespaceBaseName() + testName + "1"; // 构造第一个命名空间名称，确保测试隔离
    namespace2 = getNamespaceBaseName() + testName + "2"; // 构造第二个命名空间名称，确保测试隔离
    Properties properties = getProperties(testName); // 获取测试所需的数据库配置属性
    writeConfigFile(properties); // 将配置属性写入配置文件，供SchemaLoader使用
    writeSchemaFile(IMPORT_SCHEMA_FILE_PATH, getImportSchemaJsonMap()); // 将导入的Schema定义写入JSON文件
    StorageFactory factory = StorageFactory.create(properties); // 创建存储工厂实例
    storageAdmin = factory.getStorageAdmin(); // 从工厂获取存储管理器，用于非事务操作
    TransactionFactory transactionFactory = TransactionFactory.create(properties); // 创建事务工厂实例
    transactionAdmin = transactionFactory.getTransactionAdmin(); // 从工厂获取事务管理器，用于事务操作
  }

  @BeforeEach // 在每个测试方法执行前运行，用于清理测试数据
  public void setUp() throws Exception { // 每个测试前的设置方法，确保测试环境干净
    dropTablesIfExist(); // 删除可能存在的测试表，避免测试间的数据污染
  }

  protected void initialize(String testName) throws Exception {} // 初始化钩子方法，子类可重写以执行特定的初始化逻辑，默认为空实现

  protected String getTestName() { // 获取测试名称的方法，子类可重写以自定义测试名称
    return TEST_NAME; // 返回默认的测试名称常量
  }

  protected abstract Properties getProperties(String testName); // 抽象方法，子类必须实现以返回测试所需的数据库配置属性

  protected void writeConfigFile(Properties properties) throws IOException { // 将配置属性写入配置文件的方法
    try (OutputStream outputStream = Files.newOutputStream(CONFIG_FILE_PATH)) { // 创建配置文件的输出流，使用try-with-resources确保自动关闭
      properties.store(outputStream, null); // 将属性以键值对格式写入输出流，第二个参数为注释（此处为null）
    }
  }

  protected String getNamespaceBaseName() { // 获取命名空间基础名称的方法，子类可重写以自定义前缀
    return NAMESPACE_BASE_NAME; // 返回默认的命名空间基础名称常量
  }

  protected Map<String, Object> getImportSchemaJsonMap() { // 构造导入Schema的JSON映射结构，定义要导入的表及其配置
    return ImmutableMap.of( // 创建不可变的Map，包含两个表的导入配置
        namespace1 + "." + TABLE_1, // 第一个表的完整名称（命名空间.表名）
        ImmutableMap.<String, Object>builder() // 创建第一个表的配置Map构建器
            .put("transaction", true) // 设置该表为事务表，需要事务支持
            .put("override-columns-type", getImportableTableOverrideColumnsType()) // 设置列类型覆盖配置，允许修改导入表的列类型
            .build(), // 构建第一个表的配置Map
        namespace2 + "." + TABLE_2, // 第二个表的完整名称（命名空间.表名）
        ImmutableMap.<String, Object>builder().put("transaction", false).build()); // 创建第二个表的配置Map，设置为非事务表
  }

  protected void writeSchemaFile(Path schemaFilePath, Map<String, Object> schemaJsonMap) // 将Schema的JSON映射写入指定路径的文件
      throws IOException { // 可能抛出IO异常
    Gson gson = new Gson(); // 创建Gson实例用于JSON序列化
    try (Writer writer = Files.newBufferedWriter(schemaFilePath)) { // 创建文件的缓冲写入器，使用try-with-resources确保自动关闭
      gson.toJson(schemaJsonMap, writer); // 将Schema映射序列化为JSON并写入文件
    }
  }

  protected List<String> getCommandArgsForImport(Path configFilePath, Path schemaFilePath) { // 构造SchemaLoader导入命令的参数列表
    return ImmutableList.of( // 创建不可变的参数列表
        "--config", // 配置文件路径的参数标志
        configFilePath.toString(), // 配置文件的绝对路径字符串
        "--schema-file", // Schema文件路径的参数标志
        schemaFilePath.toString(), // Schema文件的绝对路径字符串
        "--import"); // 执行导入操作的参数标志
  }

  @AfterAll // 在所有测试方法执行后运行一次，用于清理测试环境
  public void afterAll() throws Exception { // 测试后的清理方法，删除测试表、命名空间和临时文件
    try { // 尝试清理测试表和命名空间
      dropTablesIfExist(); // 删除测试表和命名空间
    } catch (Exception e) { // 捕获清理过程中的异常
      logger.warn("Failed to drop tables", e); // 记录警告日志，但不中断清理流程
    }

    try { // 尝试关闭事务管理器
      if (transactionAdmin != null) { // 检查事务管理器是否已初始化
        transactionAdmin.close(); // 关闭事务管理器，释放资源
      }
    } catch (Exception e) { // 捕获关闭过程中的异常
      logger.warn("Failed to close transaction admin", e); // 记录警告日志
    }

    try { // 尝试关闭存储管理器
      if (storageAdmin != null) { // 检查存储管理器是否已初始化
        storageAdmin.close(); // 关闭存储管理器，释放资源
      }
    } catch (Exception e) { // 捕获关闭过程中的异常
      logger.warn("Failed to close storage admin", e); // 记录警告日志
    }

    // Delete the files
    Files.delete(CONFIG_FILE_PATH); // 删除配置文件
    Files.delete(IMPORT_SCHEMA_FILE_PATH); // 删除Schema导入文件
  }

  private void dropTablesIfExist() throws Exception { // 删除可能存在的测试表和命名空间的私有方法
    transactionAdmin.dropTable(namespace1, getImportedTableName1(), true); // 删除第一个命名空间中的事务表，true表示忽略表不存在异常
    transactionAdmin.dropNamespace(namespace1, true); // 删除第一个命名空间，true表示忽略命名空间不存在异常
    storageAdmin.dropTable(namespace2, TABLE_2, true); // 删除第二个命名空间中的非事务表，true表示忽略表不存在异常
    storageAdmin.dropNamespace(namespace2, true); // 删除第二个命名空间，true表示忽略命名空间不存在异常
  }

  protected abstract void createImportableTable(String namespace, String table) throws Exception; // 抽象方法，子类必须实现以创建可导入的测试表

  protected abstract void createNonImportableTable(String namespace, String table) throws Exception; // 抽象方法，子类必须实现以创建不可导入的测试表（用于测试错误场景）

  protected abstract void dropNonImportableTable(String namespace, String table) throws Exception; // 抽象方法，子类必须实现以删除不可导入的测试表

  protected abstract Map<String, DataType> getImportableTableOverrideColumnsType(); // 抽象方法，子类必须实现以返回可导入表的列类型覆盖配置

  protected abstract TableMetadata getImportableTableMetadata(boolean hasTypeOverride); // 抽象方法，子类必须实现以返回可导入表的元数据，参数指示是否有类型覆盖

  protected void waitForDifferentSessionDdl() { // 等待不同会话DDL操作完成的方法，用于处理某些数据库的DDL延迟
    // No wait by default. // 默认不等待，子类可重写以实现特定的等待逻辑
  }

  @Test // 标记为测试方法
  public void importTables_ImportableTablesGiven_ShouldImportProperly() throws Exception { // 测试导入可导入表的功能，验证导入是否正确执行
    // Arrange
    waitForDifferentSessionDdl(); // 等待DDL操作完成，确保之前的操作已生效
    transactionAdmin.createNamespace(namespace1); // 创建第一个命名空间，用于存储事务表

    waitForDifferentSessionDdl(); // 等待DDL操作完成
    storageAdmin.createNamespace(namespace2); // 创建第二个命名空间，用于存储非事务表

    waitForDifferentSessionDdl(); // 等待DDL操作完成
    // TABLE_1 set options to override column types.
    createImportableTable(namespace1, TABLE_1); // 创建第一个可导入表，该表配置了列类型覆盖选项

    waitForDifferentSessionDdl(); // 等待DDL操作完成
    // TABLE_2 does not set options to override column types.
    createImportableTable(namespace2, TABLE_2); // 创建第二个可导入表，该表没有配置列类型覆盖选项

    // Act
    waitForDifferentSessionDdl(); // 等待DDL操作完成
    int exitCode = // 执行SchemaLoader导入命令并获取退出码
        executeWithArgs(getCommandArgsForImport(CONFIG_FILE_PATH, IMPORT_SCHEMA_FILE_PATH));

    // Assert
    assertThat(exitCode).isEqualTo(0); // 验证命令执行成功，退出码为0
    assertThat(transactionAdmin.tableExists(namespace1, getImportedTableName1())).isTrue(); // 验证第一个事务表已成功导入
    assertThat(storageAdmin.tableExists(namespace2, TABLE_2)).isTrue(); // 验证第二个非事务表已成功导入
    assertThat(transactionAdmin.getTableMetadata(namespace1, getImportedTableName1())) // 验证第一个事务表的元数据是否与预期一致（包含类型覆盖）
        .isEqualTo(getImportableTableMetadata(true));
    assertThat(storageAdmin.getTableMetadata(namespace2, TABLE_2)) // 验证第二个非事务表的元数据是否与预期一致（无类型覆盖）
        .isEqualTo(getImportableTableMetadata(false));
    assertThat(transactionAdmin.coordinatorTablesExist()).isFalse(); // 验证协调表不存在，确保没有创建事务协调表
  }

  @Test // 标记为测试方法
  public void importTables_ImportableTablesAndNonRelatedSameNameTableGiven_ShouldImportProperly() // 测试在存在无关同名表的情况下导入可导入表的功能
      throws Exception { // 可能抛出异常
    // Arrange
    waitForDifferentSessionDdl(); // 等待DDL操作完成
    transactionAdmin.createNamespace(namespace1); // 创建第一个命名空间

    waitForDifferentSessionDdl(); // 等待DDL操作完成
    storageAdmin.createNamespace(namespace2); // 创建第二个命名空间

    waitForDifferentSessionDdl(); // 等待DDL操作完成
    createImportableTable(namespace1, TABLE_1); // 在第一个命名空间创建可导入表TABLE_1

    waitForDifferentSessionDdl(); // 等待DDL操作完成
    createImportableTable(namespace2, TABLE_2); // 在第二个命名空间创建可导入表TABLE_2

    // Create non-related tables.
    waitForDifferentSessionDdl(); // 等待DDL操作完成
    createNonImportableTable(namespace1, TABLE_2); // 在第一个命名空间创建不可导入的无关表TABLE_2
    waitForDifferentSessionDdl(); // 等待DDL操作完成
    createNonImportableTable(namespace2, TABLE_1); // 在第二个命名空间创建不可导入的无关表TABLE_1

    try { // 使用try-finally确保清理无关表
      // Act
      waitForDifferentSessionDdl(); // 等待DDL操作完成
      int exitCode = // 执行SchemaLoader导入命令并获取退出码
          executeWithArgs(getCommandArgsForImport(CONFIG_FILE_PATH, IMPORT_SCHEMA_FILE_PATH));

      // Assert
      assertThat(exitCode).isEqualTo(0); // 验证命令执行成功，退出码为0
      assertThat(transactionAdmin.tableExists(namespace1, getImportedTableName1())).isTrue(); // 验证第一个事务表已成功导入
      assertThat(storageAdmin.tableExists(namespace2, TABLE_2)).isTrue(); // 验证第二个非事务表已成功导入
      assertThat(transactionAdmin.coordinatorTablesExist()).isFalse(); // 验证协调表不存在
    } finally { // 无论测试成功与否，都执行清理
      try { // 尝试删除第一个命名空间的无关表
        dropNonImportableTable(namespace1, TABLE_2);
      } catch (Exception e) { // 捕获删除异常
        logger.warn("Failed to drop non-importable table. {}.{}", namespace1, TABLE_2, e); // 记录警告日志
      }

      try { // 尝试删除第二个命名空间的无关表
        dropNonImportableTable(namespace2, TABLE_1);
      } catch (Exception e) { // 捕获删除异常
        logger.warn("Failed to drop non-importable table. {}.{}", namespace2, TABLE_1, e); // 记录警告日志
      }
    }
  }

  @Test // 标记为测试方法
  public void importTables_NonImportableTablesGiven_ShouldThrowIllegalArgumentException() // 测试导入不可导入表时是否抛出异常
      throws Exception { // 可能抛出异常
    // Arrange
    waitForDifferentSessionDdl(); // 等待DDL操作完成
    transactionAdmin.createNamespace(namespace1); // 创建第一个命名空间

    waitForDifferentSessionDdl(); // 等待DDL操作完成
    storageAdmin.createNamespace(namespace2); // 创建第二个命名空间

    waitForDifferentSessionDdl(); // 等待DDL操作完成
    createNonImportableTable(namespace1, TABLE_1); // 在第一个命名空间创建不可导入的表TABLE_1

    waitForDifferentSessionDdl(); // 等待DDL操作完成
    createNonImportableTable(namespace2, TABLE_2); // 在第二个命名空间创建不可导入的表TABLE_2

    // Act
    waitForDifferentSessionDdl(); // 等待DDL操作完成
    int exitCode = // 执行SchemaLoader导入命令并获取退出码
        executeWithArgs(getCommandArgsForImport(CONFIG_FILE_PATH, IMPORT_SCHEMA_FILE_PATH));

    // Assert
    assertThat(exitCode).isEqualTo(1); // 验证命令执行失败，退出码为1
    dropNonImportableTable(namespace1, TABLE_1); // 清理第一个命名空间的不可导入表
    dropNonImportableTable(namespace2, TABLE_2); // 清理第二个命名空间的不可导入表
  }

  protected String getImportedTableName1() { // 获取导入后的第一个表名称的方法，子类可重写以自定义表名
    return TABLE_1; // 返回默认的表名常量
  }

  protected int executeWithArgs(List<String> args) { // 执行SchemaLoader命令的方法，传入参数列表并返回退出码
    return SchemaLoader.mainInternal(args.toArray(new String[0])); // 调用SchemaLoader的内部main方法执行导入操作
  }
}