package com.scalar.db.api; // 定义包名，声明该类属于com.scalar.db.api包

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于断言测试结果
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ断言库的静态方法，用于验证是否抛出异常

import com.scalar.db.exception.storage.ExecutionException; // 导入ScalarDB存储执行异常类
import com.scalar.db.io.Column; // 导入ScalarDB列类，表示数据表中的列
import com.scalar.db.io.DataType; // 导入ScalarDB数据类型枚举，定义支持的数据类型
import com.scalar.db.service.StorageFactory; // 导入ScalarDB存储工厂类，用于创建存储和管理员实例
import java.sql.SQLException; // 导入Java SQL异常类，用于处理数据库操作异常
import java.util.ArrayList; // 导入Java集合框架的ArrayList类，实现动态数组
import java.util.Collections; // 导入Java集合框架的Collections类，提供集合操作工具方法
import java.util.HashSet; // 导入Java集合框架的HashSet类，实现哈希集合
import java.util.List; // 导入Java集合框架的List接口，定义有序集合
import java.util.Map; // 导入Java集合框架的Map接口，定义键值对映射
import java.util.Optional; // 导入Java util包的Optional类，用于包装可能为null的值
import java.util.Properties; // 导入Java util包的Properties类，用于配置属性管理
import java.util.Set; // 导入Java集合框架的Set接口，定义不重复元素的集合
import java.util.stream.Collectors; // 导入Java流API的Collectors类，提供流收集器工具
import org.junit.jupiter.api.AfterAll; // 导入JUnit 5的AfterAll注解，标记在所有测试方法执行后运行的方法
import org.junit.jupiter.api.AfterEach; // 导入JUnit 5的AfterEach注解，标记在每个测试方法执行后运行的方法
import org.junit.jupiter.api.BeforeAll; // 导入JUnit 5的BeforeAll注解，标记在所有测试方法执行前运行的方法
import org.junit.jupiter.api.BeforeEach; // 导入JUnit 5的BeforeEach注解，标记在每个测试方法执行前运行的方法
import org.junit.jupiter.api.Test; // 导入JUnit 5的Test注解，标记测试方法
import org.junit.jupiter.api.TestInstance; // 导入JUnit 5的TestInstance注解，配置测试实例生命周期
import org.slf4j.Logger; // 导入SLF4J日志接口，提供日志记录功能
import org.slf4j.LoggerFactory; // 导入SLF4J日志工厂类，用于创建Logger实例

@TestInstance(TestInstance.Lifecycle.PER_CLASS) // 配置测试实例生命周期为PER_CLASS，即整个测试类使用同一个实例
public abstract class DistributedStorageAdminImportTableIntegrationTestBase { // 定义抽象测试基类，用于验证分布式存储管理员导入表功能的集成测试
  private static final Logger logger = // 声明静态日志记录器，用于记录测试执行过程中的日志信息
      LoggerFactory.getLogger(DistributedStorageAdminImportTableIntegrationTestBase.class); // 通过工厂方法创建Logger实例，绑定到当前测试类

  private static final String TEST_NAME = "storage_import"; // 定义静态常量，指定测试名称为storage_import，用于标识本次测试
  private static final String NAMESPACE = "int_test_" + TEST_NAME; // 定义静态常量，构建测试命名空间名称，格式为int_test_storage_import
  protected final List<TestData> testDataList = new ArrayList<>(); // 声明受保护的测试数据列表，用于存储所有测试表的测试数据对象
  protected DistributedStorageAdmin admin; // 声明受保护的分布式存储管理员对象，用于执行表导入、删除等管理操作
  protected DistributedStorage storage; // 声明受保护的分布式存储对象，用于执行数据的增删改查操作

  @BeforeAll // 标注在所有测试方法执行前只运行一次的初始化方法
  public void beforeAll() throws Exception { // 定义beforeAll方法，在所有测试开始前执行，抛出异常以处理可能的错误
    initialize(TEST_NAME); // 调用initialize方法进行测试初始化，传入测试名称参数
  }

  protected void initialize(String testName) throws Exception {} // 定义受保护的初始化方法，供子类重写以实现具体的初始化逻辑，默认为空实现

  protected abstract Properties getProperties(String testName); // 定义抽象方法，要求子类实现并返回测试所需的配置属性对象

  protected String getNamespace() { // 定义受保护的方法，返回当前测试使用的命名空间名称
    return NAMESPACE; // 返回静态常量NAMESPACE的值
  }

  protected Map<String, String> getCreationOptions() { // 定义受保护的方法，返回创建表的选项配置
    return Collections.emptyMap(); // 返回空的不可变Map，表示不使用特殊的创建选项
  }

  private void dropTable() throws Exception { // 定义私有方法，用于删除测试创建的所有表和命名空间
    for (TestData testData : testDataList) { // 遍历测试数据列表中的每个测试数据对象
      if (!testData.isImportableTable()) { // 判断当前表是否为不可导入的表
        dropNonImportableTable(testData.getTableName()); // 如果是不可导入的表，调用子类实现的特定删除方法
      } else { // 如果是可导入的表
        admin.dropTable(getNamespace(), testData.getTableName()); // 使用管理员对象删除该表
      }
    }
    if (!admin.namespaceExists(getNamespace())) { // 检查命名空间是否存在
      // Create metadata to be able to delete the namespace using the Admin // 注释说明：创建元数据以便能够使用管理员删除命名空间
      admin.repairNamespace(getNamespace(), getCreationOptions()); // 如果命名空间不存在，先修复命名空间元数据
    }
    admin.dropNamespace(getNamespace()); // 使用管理员对象删除整个命名空间
  }

  @BeforeEach // 标注在每个测试方法执行前运行的设置方法
  protected void setUp() throws Exception { // 定义setUp方法，在每个测试开始前执行，初始化存储和管理员对象
    StorageFactory factory = StorageFactory.create(getProperties(TEST_NAME)); // 使用测试配置创建存储工厂实例
    admin = factory.getStorageAdmin(); // 从工厂获取存储管理员对象，用于管理表和命名空间
    storage = factory.getStorage(); // 从工厂获取存储对象，用于执行数据操作
  }

  @AfterEach // 标注在每个测试方法执行后运行的清理方法
  protected void afterEach() { // 定义afterEach方法，在每个测试结束后执行，清理测试资源
    try { // 开始try块，捕获可能出现的异常
      dropTable(); // 调用dropTable方法删除所有测试创建的表
    } catch (Exception e) { // 捕获删除表时可能出现的异常
      logger.warn("Failed to drop tables", e); // 记录警告日志，提示删除表失败
    }

    try { // 开始try块，捕获可能出现的异常
      if (admin != null) { // 检查管理员对象是否不为null
        admin.close(); // 关闭管理员对象，释放相关资源
      }
    } catch (Exception e) { // 捕获关闭管理员时可能出现的异常
      logger.warn("Failed to close admin", e); // 记录警告日志，提示关闭管理员失败
    }

    testDataList.clear(); // 清空测试数据列表，为下一个测试做准备
  }

  @AfterAll // 标注在所有测试方法执行后只运行一次的清理方法
  protected void afterAll() throws Exception {} // 定义afterAll方法，在所有测试结束后执行，默认为空实现

  protected abstract List<TestData> createExistingDatabaseWithAllDataTypes() throws SQLException; // 定义抽象方法，要求子类实现并创建包含所有数据类型的现有数据库测试数据

  protected abstract List<String> getIntCompatibleColumnNamesOnExistingDatabase(String table) // 定义抽象方法，要求子类实现并返回现有数据库中与int类型兼容的列名列表
      throws SQLException; // 声明方法可能抛出SQLException异常

  protected abstract List<String> getFloatCompatibleColumnNamesOnExistingDatabase(String table) // 定义抽象方法，要求子类实现并返回现有数据库中与float类型兼容的列名列表
      throws SQLException; // 声明方法可能抛出SQLException异常

  protected abstract void dropNonImportableTable(String table) throws Exception; // 定义抽象方法，要求子类实现并删除不可导入的表

  @Test // 标注为测试方法
  public void importTable_ShouldWorkProperly() throws Exception { // 定义测试方法，验证导入表功能是否正常工作
    // Arrange // 注释说明：准备测试数据阶段
    testDataList.addAll(createExistingDatabaseWithAllDataTypes()); // 调用子类方法创建包含所有数据类型的测试数据并添加到列表中

    // Act Assert // 注释说明：执行测试并验证结果阶段
    for (TestData testData : testDataList) { // 遍历所有测试数据
      if (!testData.isImportableTable()) { // 判断当前表是否为不可导入的表
        importTable_ForNonImportableTable_ShouldThrowIllegalArgumentException( // 调用方法验证导入不可导入表应抛出异常
            testData.getTableName()); // 传入表名参数
      } else { // 如果是可导入的表
        importTable_ForImportableTable_ShouldImportProperly( // 调用方法验证导入可导入表应正常导入
            testData.getTableName(), // 传入表名
            testData.getOverrideColumnsType(), // 传入需要覆盖的列类型映射
            testData.getTableMetadata()); // 传入预期的表元数据
      }
    }
    importTable_ForNonExistingTable_ShouldThrowIllegalArgumentException(); // 验证导入不存在的表应抛出异常
    importTable_ForImportedTable_ShouldPutThenGetCorrectly(); // 验证导入的表能够正确执行Put和Get操作
  }

  @Test // 标注为测试方法
  public void importTable_ForUnsupportedDatabase_ShouldThrowUnsupportedOperationException() // 定义测试方法，验证导入不支持的数据库应抛出异常
      throws ExecutionException { // 声明方法可能抛出ExecutionException异常
    // Act Assert // 注释说明：执行测试并验证结果阶段
    assertThatThrownBy( // 使用AssertJ验证是否抛出异常
            () -> admin.importTable(getNamespace(), "unsupported_db", Collections.emptyMap())) // 尝试导入不支持的数据库表
        .isInstanceOf(UnsupportedOperationException.class); // 验证抛出的异常类型为UnsupportedOperationException
  }

  @Test // 标注为测试方法
  public void // 定义测试方法，验证将导入表的列类型从各种现有类型转换为TEXT应正确修改列类型
      alterColumnType_AlterColumnTypeFromEachExistingDataTypeToText_ForImportedTable_ShouldAlterColumnTypesCorrectly() // 方法名称描述了测试的具体场景
          throws Exception { // 声明方法可能抛出异常
    // Arrange // 注释说明：准备测试数据阶段
    testDataList.addAll(createExistingDatabaseWithAllDataTypes()); // 调用子类方法创建包含所有数据类型的测试数据并添加到列表中
    for (TestData testData : testDataList) { // 遍历所有测试数据
      if (testData.isImportableTable()) { // 判断当前表是否为可导入的表
        admin.importTable( // 调用管理员对象的importTable方法导入表
            getNamespace(), // 传入命名空间
            testData.getTableName(), // 传入表名
            Collections.emptyMap(), // 传入空的导入选项映射
            testData.getOverrideColumnsType()); // 传入需要覆盖的列类型映射
      }
    }

    for (TestData testData : testDataList) { // 再次遍历所有测试数据
      if (testData.isImportableTable()) { // 判断当前表是否为可导入的表
        // Act // 注释说明：执行测试操作阶段
        TableMetadata metadata = testData.getTableMetadata(); // 获取测试数据的表元数据
        for (String column : metadata.getColumnNames()) { // 遍历表中的所有列名
          if (!metadata.getPartitionKeyNames().contains(column) // 判断当前列不是分区键
              && !metadata.getClusteringKeyNames().contains(column)) { // 且当前列不是聚类键
            admin.alterColumnType(getNamespace(), testData.getTableName(), column, DataType.TEXT); // 调用管理员对象修改列类型为TEXT
          }
        }

        // Assert // 注释说明：验证测试结果阶段
        TableMetadata newMetadata = admin.getTableMetadata(getNamespace(), testData.getTableName()); // 获取修改后的表元数据
        assertThat(newMetadata).isNotNull(); // 验证新元数据不为null
        for (String column : metadata.getColumnNames()) { // 遍历表中的所有列名
          if (!metadata.getPartitionKeyNames().contains(column) // 判断当前列不是分区键
              && !metadata.getClusteringKeyNames().contains(column)) { // 且当前列不是聚类键
            assertThat(newMetadata.getColumnDataType(column)).isEqualTo(DataType.TEXT); // 验证新元数据中该列的数据类型为TEXT
          }
        }
      }
    }
  }

  @Test // 标注为测试方法
  public void alterColumnType_WideningConversion_ForImportedTable_ShouldAlterProperly() // 定义测试方法，验证导入表的列类型扩展转换应正确修改
      throws Exception { // 声明方法可能抛出异常
    // Arrange // 注释说明：准备测试数据阶段
    testDataList.addAll(createExistingDatabaseWithAllDataTypes()); // 调用子类方法创建包含所有数据类型的测试数据并添加到列表中
    for (TestData testData : testDataList) { // 遍历所有测试数据
      if (testData.isImportableTable()) { // 判断当前表是否为可导入的表
        admin.importTable( // 调用管理员对象的importTable方法导入表
            getNamespace(), // 传入命名空间
            testData.getTableName(), // 传入表名
            Collections.emptyMap(), // 传入空的导入选项映射
            testData.getOverrideColumnsType()); // 传入需要覆盖的列类型映射
      }
    }

    for (TestData testData : testDataList) { // 再次遍历所有测试数据
      if (testData.isImportableTable()) { // 判断当前表是否为可导入的表
        // Act // 注释说明：执行测试操作阶段
        for (String intCompatibleColumn : // 遍历与int类型兼容的列名
            getIntCompatibleColumnNamesOnExistingDatabase(testData.getTableName())) { // 获取当前表中与int兼容的列名列表
          admin.alterColumnType( // 调用管理员对象修改列类型
              getNamespace(), // 传入命名空间
              testData.getTableName(), // 传入表名
              intCompatibleColumn, // 传入要修改的列名
              DataType.BIGINT); // 将列类型修改为BIGINT，实现从int的扩展
        }
        for (String floatCompatibleColumn : // 遍历与float类型兼容的列名
            getFloatCompatibleColumnNamesOnExistingDatabase(testData.getTableName())) { // 获取当前表中与float兼容的列名列表
          admin.alterColumnType( // 调用管理员对象修改列类型
              getNamespace(), // 传入命名空间
              testData.getTableName(), // 传入表名
              floatCompatibleColumn, // 传入要修改的列名
              DataType.DOUBLE); // 将列类型修改为DOUBLE，实现从float的扩展
        }

        // Assert // 注释说明：验证测试结果阶段
        TableMetadata metadata = admin.getTableMetadata(getNamespace(), testData.getTableName()); // 获取修改后的表元数据
        assertThat(metadata).isNotNull(); // 验证元数据不为null
        for (String intCompatibleColumn : // 遍历与int类型兼容的列名
            getIntCompatibleColumnNamesOnExistingDatabase(testData.getTableName())) { // 获取当前表中与int兼容的列名列表
          assertThat(metadata.getColumnDataType(intCompatibleColumn)).isEqualTo(DataType.BIGINT); // 验证该列的数据类型已修改为BIGINT
        }
        for (String floatCompatibleColumn : // 遍历与float类型兼容的列名
            getFloatCompatibleColumnNamesOnExistingDatabase(testData.getTableName())) { // 获取当前表中与float兼容的列名列表
          assertThat(metadata.getColumnDataType(floatCompatibleColumn)).isEqualTo(DataType.DOUBLE); // 验证该列的数据类型已修改为DOUBLE
        }
      }
    }
  }

  private void importTable_ForImportableTable_ShouldImportProperly( // 定义私有方法，验证导入可导入表应正确导入
      String table, // 参数：表名
      Map<String, DataType> overrideColumnsType, // 参数：需要覆盖的列类型映射
      TableMetadata metadata) // 参数：预期的表元数据
      throws ExecutionException { // 声明方法可能抛出ExecutionException异常
    // Act // 注释说明：执行测试操作阶段
    admin.importTable(getNamespace(), table, Collections.emptyMap(), overrideColumnsType); // 调用管理员对象的importTable方法导入表

    // Assert // 注释说明：验证测试结果阶段
    assertThat(admin.namespaceExists(getNamespace())).isTrue(); // 验证命名空间存在
    assertThat(admin.tableExists(getNamespace(), table)).isTrue(); // 验证表存在
    assertThat(admin.getTableMetadata(getNamespace(), table)).isEqualTo(metadata); // 验证导入表的元数据与预期一致
  }

  private void importTable_ForNonImportableTable_ShouldThrowIllegalArgumentException(String table) { // 定义私有方法，验证导入不可导入表应抛出IllegalArgumentException
    // Act Assert // 注释说明：执行测试并验证结果阶段
    assertThatThrownBy( // 使用AssertJ验证是否抛出异常
            () -> admin.importTable(getNamespace(), table, Collections.emptyMap()), // 尝试导入不可导入的表
            "non-importable data type test failed: " + table) // 设置断言失败时的描述信息
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型为IllegalArgumentException
  }

  private void importTable_ForNonExistingTable_ShouldThrowIllegalArgumentException() { // 定义私有方法，验证导入不存在的表应抛出IllegalArgumentException
    // Act Assert // 注释说明：执行测试并验证结果阶段
    assertThatThrownBy( // 使用AssertJ验证是否抛出异常
            () -> admin.importTable(getNamespace(), "non-existing-table", Collections.emptyMap())) // 尝试导入不存在的表
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型为IllegalArgumentException
  }

  public void importTable_ForImportedTable_ShouldPutThenGetCorrectly() throws ExecutionException { // 定义公共方法，验证导入的表能够正确执行Put和Get操作
    // Arrange // 注释说明：准备测试数据阶段
    List<Put> puts = // 创建Put操作列表
        testDataList.stream() // 将测试数据列表转换为流
            .filter(TestData::isImportableTable) // 过滤出可导入的表
            .map(td -> td.getPut(getNamespace(), td.getTableName())) // 将每个测试数据转换为Put操作
            .collect(Collectors.toList()); // 收集流结果为列表
    List<Get> gets = // 创建Get操作列表
        testDataList.stream() // 将测试数据列表转换为流
            .filter(TestData::isImportableTable) // 过滤出可导入的表
            .map(td -> td.getGet(getNamespace(), td.getTableName())) // 将每个测试数据转换为Get操作
            .collect(Collectors.toList()); // 收集流结果为列表

    // Act // 注释说明：执行测试操作阶段
    for (Put put : puts) { // 遍历所有Put操作
      storage.put(put); // 调用存储对象执行Put操作，插入数据
    }
    List<Optional<Result>> results = new ArrayList<>(); // 创建结果列表，用于存储Get操作的结果
    for (Get get : gets) { // 遍历所有Get操作
      results.add(storage.get(get)); // 调用存储对象执行Get操作，并将结果添加到结果列表中
    }

    // Assert // 注释说明：验证测试结果阶段
    for (int i = 0; i < results.size(); i++) { // 遍历所有结果
      Put put = puts.get(i); // 获取对应的Put操作
      Optional<Result> optResult = results.get(i); // 获取对应的Get操作结果

      assertThat(optResult).isPresent(); // 验证结果存在，即Optional不为空
      Result result = optResult.get(); // 从Optional中获取Result对象
      Set<String> actualColumnNamesWithoutKeys = new HashSet<>(result.getContainedColumnNames()); // 创建集合，存储结果中包含的所有列名
      actualColumnNamesWithoutKeys.removeAll( // 从集合中移除分区键列名
          put.getPartitionKey().getColumns().stream() // 获取分区键的所有列并转换为流
              .map(Column::getName) // 提取列名
              .collect(Collectors.toSet())); // 收集流结果为Set

      assertThat(actualColumnNamesWithoutKeys) // 验证非键列名集合
          .containsExactlyInAnyOrderElementsOf(put.getContainedColumnNames()); // 与Put操作中包含的列名完全一致（顺序无关）
      result.getColumns().entrySet().stream() // 获取结果的所有列并转换为流
          .filter( // 过滤列
              e -> { // 使用lambda表达式定义过滤条件
                // Filter partition key columns // 注释说明：过滤分区键列
                return !put.getPartitionKey().getColumns().contains(e.getValue()); // 返回不是分区键的列
              })
          .forEach( // 对过滤后的每个列执行操作
              entry -> // 使用lambda表达式处理每个列
                  // Assert each result column is equal to the column inserted with the put // 注释说明：断言每个结果列与Put操作插入的列相等
                  assertThat(entry.getValue()).isEqualTo(put.getColumns().get(entry.getKey()))); // 验证结果列的值与Put操作中对应列的值相等
    }
  }

  /** This interface defines test data for running import table related integration tests. */ // 接口注释：定义用于运行导入表相关集成测试的测试数据接口
  public interface TestData { // 定义公共接口TestData，用于提供测试数据的统一规范

    /**
     * Returns true if the table is supported for import, false otherwise
     *
     * @return true if the table is supported for import, false otherwise
     */ // 方法注释：返回表是否支持导入，支持返回true，否则返回false
    boolean isImportableTable(); // 定义接口方法，要求实现类返回表是否可导入

    /**
     * Returns the table name
     *
     * @return the table name
     */ // 方法注释：返回表名
    String getTableName(); // 定义接口方法，要求实现类返回表名

    /**
     * Returns the columns for which the data type should be overridden when importing the table
     *
     * @return the columns for which the data type should be overridden when importing the table
     */ // 方法注释：返回导入表时需要覆盖数据类型的列
    Map<String, DataType> getOverrideColumnsType(); // 定义接口方法，要求实现类返回需要覆盖类型的列映射

    /*
     * Returns the expected table metadata of the imported table
     * @return the expected table metadata of the imported table
     */ // 方法注释：返回导入表的预期表元数据
    TableMetadata getTableMetadata(); // 定义接口方法，要求实现类返回预期的表元数据

    /**
     * Returns a sample Insert operation for the table
     *
     * @param namespace the namespace of the table
     * @param table the table name
     * @return a sample Insert operation
     */ // 方法注释：返回表的示例Insert操作
    Insert getInsert(String namespace, String table); // 定义接口方法，要求实现类返回Insert操作

    /**
     * Returns a sample Put operation for the table
     *
     * @param namespace the namespace of the table
     * @param table the table name
     * @return a sample Put operation
     */ // 方法注释：返回表的示例Put操作
    Put getPut(String namespace, String table); // 定义接口方法，要求实现类返回Put操作

    /**
     * Returns a Get operation to retrieve the record inserted with {@link #getPut(String, String)}
     * or {@link #getInsert(String, String)}
     *
     * @param namespace the namespace of the table
     * @param table the table name
     * @return a Get operation to retrieve the record inserted with {@link #getPut(String, String)}
     *     or {@link #getInsert(String, String)}
     */ // 方法注释：返回Get操作，用于检索通过getPut或getInsert插入的记录
    Get getGet(String namespace, String table); // 定义接口方法，要求实现类返回Get操作
  }
}