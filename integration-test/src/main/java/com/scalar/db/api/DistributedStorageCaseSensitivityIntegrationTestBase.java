package com.scalar.db.api;

import org.junit.jupiter.api.TestInstance;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public abstract class DistributedStorageCaseSensitivityIntegrationTestBase // 分布式存储大小写敏感集成测试基类，用于测试不同存储实现对表名、列名等标识符的大小写敏感行为，继承自DistributedStorageIntegrationTestBase以复用通用测试逻辑
    extends DistributedStorageIntegrationTestBase {

  private static final String TEST_NAME = "storage_case"; // 测试名称标识符，用于区分不同的测试场景，此处表示存储大小写敏感测试
  private static final String NAMESPACE = "Int_test_" + TEST_NAME; // 命名空间名称，使用"Int_test_"前缀加上测试名称，用于在数据库中创建隔离的测试环境
  private static final String TABLE = "Test_table"; // 表名，使用混合大小写格式，用于测试存储系统对表名大小写的处理能力
  private static final String COL_NAME1 = "Column1"; // 第一列名称，使用首字母大写格式，用于测试列名大小写敏感特性
  private static final String COL_NAME2 = "Column2"; // 第二列名称，使用首字母大写格式，用于测试列名大小写敏感特性
  private static final String COL_NAME3 = "Column3"; // 第三列名称，使用首字母大写格式，用于测试列名大小写敏感特性
  private static final String COL_NAME4 = "Column4"; // 第四列名称，使用首字母大写格式，用于测试列名大小写敏感特性
  private static final String COL_NAME5 = "Column5"; // 第五列名称，使用首字母大写格式，用于测试列名大小写敏感特性
  private static final String COL_NAME6 = "Column6"; // 第六列名称，使用首字母大写格式，用于测试列名大小写敏感特性

  @Override
  protected String getTestName() { // 获取测试名称的方法，返回当前测试场景的唯一标识符
    return TEST_NAME; // 返回预定义的测试名称常量
  }

  @Override
  protected String getNamespace() { // 获取命名空间名称的方法，用于在测试中引用隔离的数据库命名空间
    return NAMESPACE; // 返回预定义的命名空间名称常量
  }

  @Override
  protected String getTableName() { // 获取表名的方法，用于在测试中创建和操作测试表
    return TABLE; // 返回预定义的表名常量
  }

  @Override
  protected String getColumnName1() { // 获取第一列名称的方法，用于测试列操作
    return COL_NAME1; // 返回预定义的第一列名称常量
  }

  @Override
  protected String getColumnName2() { // 获取第二列名称的方法，用于测试列操作
    return COL_NAME2; // 返回预定义的第二列名称常量
  }

  @Override
  protected String getColumnName3() { // 获取第三列名称的方法，用于测试列操作
    return COL_NAME3; // 返回预定义的第三列名称常量
  }

  @Override
  protected String getColumnName4() { // 获取第四列名称的方法，用于测试列操作
    return COL_NAME4; // 返回预定义的第四列名称常量
  }

  @Override
  protected String getColumnName5() { // 获取第五列名称的方法，用于测试列操作
    return COL_NAME5; // 返回预定义的第五列名称常量
  }

  @Override
  protected String getColumnName6() { // 获取第六列名称的方法，用于测试列操作
    return COL_NAME6; // 返回预定义的第六列名称常量
  }
}
