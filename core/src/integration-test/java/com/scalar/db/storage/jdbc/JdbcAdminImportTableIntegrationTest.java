package com.scalar.db.storage.jdbc;

import static org.assertj.core.api.Assertions.assertThat;

import com.scalar.db.api.DistributedStorageAdminImportTableIntegrationTestBase;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.DataType;
import java.sql.SQLException;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIf;
import org.junit.jupiter.api.condition.EnabledIf;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class JdbcAdminImportTableIntegrationTest // JDBC数据库管理员导入表集成测试类，继承自分布式存储管理员导入表集成测试基类，用于测试JDBC存储实现的表导入功能
    extends DistributedStorageAdminImportTableIntegrationTestBase {
  private static final Logger logger = // 日志记录器，用于记录测试过程中的警告和错误信息
      LoggerFactory.getLogger(JdbcAdminImportTableIntegrationTest.class);

  private JdbcAdminImportTestUtils testUtils; // JDBC导入表测试工具类实例，用于创建测试数据库、执行SQL操作等辅助功能

  @Override
  protected Properties getProperties(String testName) { // 获取测试属性配置方法，根据测试名称返回JDBC环境配置属性
    Properties properties = JdbcEnv.getProperties(testName); // 从JdbcEnv获取指定测试名称的属性配置
    testUtils = new JdbcAdminImportTestUtils(properties); // 使用属性配置初始化测试工具类实例
    return JdbcEnv.getProperties(testName); // 返回JDBC环境属性配置
  }

  @Override
  public void afterAll() { // 测试类所有测试执行后的清理方法，负责关闭测试工具和清理资源
    try {
      super.afterAll(); // 调用父类的afterAll方法执行基础清理操作
    } catch (Exception e) {
      logger.warn("Failed to call super.afterAll", e); // 记录父类清理失败的警告信息
    }

    try {
      if (testUtils != null) { // 检查测试工具实例是否不为空
        testUtils.close(); // 关闭测试工具，释放数据库连接等资源
      }
    } catch (Exception e) {
      logger.warn("Failed to close test utils", e); // 记录测试工具关闭失败的警告信息
    }
  }

  @Override
  protected List<TestData> createExistingDatabaseWithAllDataTypes() throws SQLException { // 创建包含所有数据类型的现有数据库方法，返回测试数据列表
    return testUtils.createExistingDatabaseWithAllDataTypes(getNamespace()); // 委托给测试工具类创建包含所有数据类型的测试表和测试数据
  }

  @Override
  protected List<String> getIntCompatibleColumnNamesOnExistingDatabase(String table) { // 获取现有数据库中与INT类型兼容的列名列表方法
    return testUtils.getIntCompatibleColumnNamesOnExistingDatabase(table); // 委托给测试工具类获取指定表中与INT类型兼容的列名
  }

  @Override
  protected List<String> getFloatCompatibleColumnNamesOnExistingDatabase(String table) { // 获取现有数据库中与FLOAT类型兼容的列名列表方法
    return testUtils.getFloatCompatibleColumnNamesOnExistingDatabase(table); // 委托给测试工具类获取指定表中与FLOAT类型兼容的列名
  }

  @Override
  protected void dropNonImportableTable(String table) throws SQLException { // 删除不可导入的表方法，用于清理测试环境
    testUtils.dropTable(getNamespace(), table); // 委托给测试工具类删除指定命名空间中的表
  }

  @SuppressWarnings("unused")
  private boolean isOracle() { // 判断当前数据库是否为Oracle数据库
    return JdbcEnv.isOracle(); // 调用JdbcEnv静态方法判断是否为Oracle数据库
  }

  @SuppressWarnings("unused")
  private boolean isSqlServer() { // 判断当前数据库是否为SQL Server数据库
    return JdbcEnv.isSqlServer(); // 调用JdbcEnv静态方法判断是否为SQL Server数据库
  }

  @SuppressWarnings("unused")
  private boolean isDb2() { // 判断当前数据库是否为DB2数据库
    return JdbcEnv.isDb2(); // 调用JdbcEnv静态方法判断是否为DB2数据库
  }

  @SuppressWarnings("unused")
  private boolean isSqlite() { // 判断当前数据库是否为SQLite数据库
    return JdbcEnv.isSqlite(); // 调用JdbcEnv静态方法判断是否为SQLite数据库
  }

  @SuppressWarnings("unused")
  private boolean isTidb() { // 判断当前数据库是否为TiDB数据库
    return testUtils.isTidb(); // 调用测试工具类方法判断是否为TiDB数据库
  }

  @SuppressWarnings("unused")
  private boolean isColumnTypeConversionToTextNotFullySupported() { // 判断列类型转换为TEXT是否不完全支持的方法
    return JdbcEnv.isDb2() // DB2数据库不完全支持列类型转换为TEXT
        || JdbcEnv.isSqlServer() // SQL Server数据库不完全支持列类型转换为TEXT
        || JdbcEnv.isOracle() // Oracle数据库不完全支持列类型转换为TEXT
        || JdbcEnv.isSqlite() // SQLite数据库不完全支持列类型转换为TEXT
        || isTidb(); // TiDB数据库不完全支持列类型转换为TEXT
  }

  @SuppressWarnings("unused")
  private boolean isWideningColumnTypeConversionNotFullySupported() { // 判断列类型扩展转换是否不完全支持的方法
    return JdbcEnv.isOracle() || JdbcEnv.isSqlite(); // Oracle和SQLite数据库不完全支持列类型扩展转换
  }

  @Test
  @Override
  @DisabledIf("isSqlite")
  public void importTable_ShouldWorkProperly() throws Exception { // 测试表导入功能正常工作的方法，在非SQLite数据库上执行
    super.importTable_ShouldWorkProperly(); // 调用父类方法执行表导入功能测试
  }

  @Test
  @Override
  @EnabledIf("isSqlite")
  public void importTable_ForUnsupportedDatabase_ShouldThrowUnsupportedOperationException() // 测试在不支持的数据库上导入表应抛出UnsupportedOperationException的方法，仅在SQLite数据库上执行
      throws ExecutionException {
    super.importTable_ForUnsupportedDatabase_ShouldThrowUnsupportedOperationException(); // 调用父类方法测试在不支持导入的数据库上抛出异常
  }

  @Test
  @Override
  @DisabledIf("isColumnTypeConversionToTextNotFullySupported")
  public void // 测试将导入表中所有现有数据类型转换为TEXT类型的方法，在不完全支持转换的数据库上禁用
      alterColumnType_AlterColumnTypeFromEachExistingDataTypeToText_ForImportedTable_ShouldAlterColumnTypesCorrectly()
          throws Exception {
    super // 调用父类方法执行列类型转换测试
        .alterColumnType_AlterColumnTypeFromEachExistingDataTypeToText_ForImportedTable_ShouldAlterColumnTypesCorrectly();
  }

  @Test
  @EnabledIf("isSqlServer")
  public void // SQL Server专用测试：将导入表中所有现有数据类型转换为TEXT类型的方法，仅在SQL Server数据库上执行
      alterColumnType_SqlServer_AlterColumnTypeFromEachExistingDataTypeToText_ForImportedTable_ShouldAlterColumnTypesCorrectly()
          throws Exception {
    // Arrange
    testDataList.addAll(createExistingDatabaseWithAllDataTypes()); // 准备阶段：创建包含所有数据类型的测试数据并添加到测试数据列表
    for (TestData testData : testDataList) { // 遍历所有测试数据
      if (testData.isImportableTable()) { // 检查表是否可导入
        admin.importTable( // 导入表到ScalarDB
            getNamespace(), // 获取命名空间
            testData.getTableName(), // 获取表名
            Collections.emptyMap(), // 使用空映射作为列名映射
            testData.getOverrideColumnsType()); // 使用覆盖的列类型
      }
    }

    for (TestData testData : testDataList) { // 遍历所有测试数据
      if (testData.isImportableTable()) { // 检查表是否可导入
        // Act
        TableMetadata metadata = testData.getTableMetadata(); // 获取表元数据
        for (String column : metadata.getColumnNames()) { // 遍历所有列名
          if (!metadata.getPartitionKeyNames().contains(column) // 检查列是否不是分区键
              && !metadata.getClusteringKeyNames().contains(column)) { // 检查列是否不是聚簇键
            if (Objects.equals(column, "col16")) { // 检查列是否为col16
              // Conversion from IMAGE to VARCHAR(8000) is not supported in SQL Server engine
              continue; // 跳过IMAGE类型列，因为SQL Server引擎不支持IMAGE到VARCHAR(8000)的转换
            }
            admin.alterColumnType(getNamespace(), testData.getTableName(), column, DataType.TEXT); // 将列类型更改为TEXT
          }
        }

        // Assert
        TableMetadata newMetadata = admin.getTableMetadata(getNamespace(), testData.getTableName()); // 获取更新后的表元数据
        assertThat(newMetadata).isNotNull(); // 断言新元数据不为空
        for (String column : metadata.getColumnNames()) { // 遍历所有列名
          if (!metadata.getPartitionKeyNames().contains(column) // 检查列是否不是分区键
              && !metadata.getClusteringKeyNames().contains(column)) { // 检查列是否不是聚簇键
            if (Objects.equals(column, "col16")) { // 检查列是否为col16
              continue; // 跳过col16列
            }
            assertThat(newMetadata.getColumnDataType(column)).isEqualTo(DataType.TEXT); // 断言列数据类型为TEXT
          }
        }
      }
    }
  }

  @Test
  @EnabledIf("isDb2")
  public void // DB2专用测试：将导入表中所有现有数据类型转换为TEXT类型的方法，仅在DB2数据库上执行
      alterColumnType_Db2_AlterColumnTypeFromEachExistingDataTypeToText_ForImportedTable_ShouldAlterColumnTypesCorrectly()
          throws Exception {
    // Arrange
    testDataList.addAll(createExistingDatabaseWithAllDataTypes()); // 准备阶段：创建包含所有数据类型的测试数据并添加到测试数据列表
    for (TestData testData : testDataList) { // 遍历所有测试数据
      if (testData.isImportableTable()) { // 检查表是否可导入
        admin.importTable( // 导入表到ScalarDB
            getNamespace(), // 获取命名空间
            testData.getTableName(), // 获取表名
            Collections.emptyMap(), // 使用空映射作为列名映射
            testData.getOverrideColumnsType()); // 使用覆盖的列类型
      }
    }

    for (TestData testData : testDataList) { // 遍历所有测试数据
      if (testData.isImportableTable()) { // 检查表是否可导入
        // Act
        TableMetadata metadata = testData.getTableMetadata(); // 获取表元数据
        for (String column : metadata.getColumnNames()) { // 遍历所有列名
          if (!metadata.getPartitionKeyNames().contains(column) // 检查列是否不是分区键
              && !metadata.getClusteringKeyNames().contains(column)) { // 检查列是否不是聚簇键
            if (metadata.getColumnDataType(column).equals(DataType.BLOB)) { // 检查列数据类型是否为BLOB
              // Conversion from BLOB to TEXT is not supported in Db2 engine
              continue; // 跳过BLOB类型列，因为DB2引擎不支持BLOB到TEXT的转换
            }
            admin.alterColumnType(getNamespace(), testData.getTableName(), column, DataType.TEXT); // 将列类型更改为TEXT
          }
        }

        // Assert
        TableMetadata newMetadata = admin.getTableMetadata(getNamespace(), testData.getTableName()); // 获取更新后的表元数据
        assertThat(newMetadata).isNotNull(); // 断言新元数据不为空
        for (String column : metadata.getColumnNames()) { // 遍历所有列名
          if (!metadata.getPartitionKeyNames().contains(column) // 检查列是否不是分区键
              && !metadata.getClusteringKeyNames().contains(column)) { // 检查列是否不是聚簇键
            if (metadata.getColumnDataType(column).equals(DataType.BLOB)) { // 检查列数据类型是否为BLOB
              continue; // 跳过BLOB类型列
            }
            assertThat(newMetadata.getColumnDataType(column)).isEqualTo(DataType.TEXT); // 断言列数据类型为TEXT
          }
        }
      }
    }
  }

  @Test
  @EnabledIf("isTidb")
  public void // TiDB专用测试：将导入表中所有现有数据类型转换为TEXT类型的方法，仅在TiDB数据库上执行
      alterColumnType_Tidb_AlterColumnTypeFromEachExistingDataTypeToText_ForImportedTable_ShouldAlterColumnTypesCorrectly()
          throws Exception {
    // Arrange
    testDataList.addAll(createExistingDatabaseWithAllDataTypes()); // 准备阶段：创建包含所有数据类型的测试数据并添加到测试数据列表
    for (TestData testData : testDataList) { // 遍历所有测试数据
      if (testData.isImportableTable()) { // 检查表是否可导入
        admin.importTable( // 导入表到ScalarDB
            getNamespace(), // 获取命名空间
            testData.getTableName(), // 获取表名
            Collections.emptyMap(), // 使用空映射作为列名映射
            testData.getOverrideColumnsType()); // 使用覆盖的列类型
      }
    }

    for (TestData testData : testDataList) { // 遍历所有测试数据
      if (testData.isImportableTable()) { // 检查表是否可导入
        // Act
        TableMetadata metadata = testData.getTableMetadata(); // 获取表元数据
        for (String column : metadata.getColumnNames()) { // 遍历所有列名
          if (!metadata.getPartitionKeyNames().contains(column) // 检查列是否不是分区键
              && !metadata.getClusteringKeyNames().contains(column)) { // 检查列是否不是聚簇键
            if (metadata.getColumnDataType(column).equals(DataType.BLOB)) { // 检查列数据类型是否为BLOB
              // Conversion from BLOB to TEXT is not supported in TiDB
              continue; // 跳过BLOB类型列，因为TiDB不支持BLOB到TEXT的转换
            }
            admin.alterColumnType(getNamespace(), testData.getTableName(), column, DataType.TEXT); // 将列类型更改为TEXT
          }
        }

        // Assert
        TableMetadata newMetadata = admin.getTableMetadata(getNamespace(), testData.getTableName()); // 获取更新后的表元数据
        assertThat(newMetadata).isNotNull(); // 断言新元数据不为空
        for (String column : metadata.getColumnNames()) { // 遍历所有列名
          if (!metadata.getPartitionKeyNames().contains(column) // 检查列是否不是分区键
              && !metadata.getClusteringKeyNames().contains(column)) { // 检查列是否不是聚簇键
            if (metadata.getColumnDataType(column).equals(DataType.BLOB)) { // 检查列数据类型是否为BLOB
              continue; // 跳过BLOB类型列
            }
            assertThat(newMetadata.getColumnDataType(column)).isEqualTo(DataType.TEXT); // 断言列数据类型为TEXT
          }
        }
      }
    }
  }

  @Test
  @Override
  @DisabledIf("isWideningColumnTypeConversionNotFullySupported")
  public void alterColumnType_WideningConversion_ForImportedTable_ShouldAlterProperly() // 测试导入表列类型扩展转换功能的方法，在不完全支持扩展转换的数据库上禁用
      throws Exception {
    super.alterColumnType_WideningConversion_ForImportedTable_ShouldAlterProperly(); // 调用父类方法执行列类型扩展转换测试
  }

  @Test
  @EnabledIf("isOracle")
  public void alterColumnType_Oracle_WideningConversion_ForImportedTable_ShouldAlterProperly() // Oracle专用测试：导入表列类型扩展转换功能的方法，仅在Oracle数据库上执行
      throws Exception {
    // Arrange
    testDataList.addAll(createExistingDatabaseWithAllDataTypes()); // 准备阶段：创建包含所有数据类型的测试数据并添加到测试数据列表
    for (TestData testData : testDataList) { // 遍历所有测试数据
      if (testData.isImportableTable()) { // 检查表是否可导入
        admin.importTable( // 导入表到ScalarDB
            getNamespace(), // 获取命名空间
            testData.getTableName(), // 获取表名
            Collections.emptyMap(), // 使用空映射作为列名映射
            testData.getOverrideColumnsType()); // 使用覆盖的列类型
      }
    }

    for (TestData testData : testDataList) { // 遍历所有测试数据
      if (testData.isImportableTable()) { // 检查表是否可导入
        // Act
        for (String intCompatibleColumn : // 遍历表中与INT类型兼容的列
            getIntCompatibleColumnNamesOnExistingDatabase(testData.getTableName())) { // 获取与INT类型兼容的列名列表
          admin.alterColumnType( // 将列类型更改为BIGINT
              getNamespace(), testData.getTableName(), intCompatibleColumn, DataType.BIGINT); // 执行列类型扩展转换
        }
        // Conversion from FLOAT TO DOUBLE is not supported in Oracle engine

        // Assert
        TableMetadata metadata = admin.getTableMetadata(getNamespace(), testData.getTableName()); // 获取更新后的表元数据
        assertThat(metadata).isNotNull(); // 断言元数据不为空
        for (String intCompatibleColumn : // 遍历表中与INT类型兼容的列
            getIntCompatibleColumnNamesOnExistingDatabase(testData.getTableName())) { // 获取与INT类型兼容的列名列表
          assertThat(metadata.getColumnDataType(intCompatibleColumn)).isEqualTo(DataType.BIGINT); // 断言列数据类型为BIGINT
        }
      }
    }
  }
}
