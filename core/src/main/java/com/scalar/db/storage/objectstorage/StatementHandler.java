package com.scalar.db.storage.objectstorage; // 声明ObjectStorage存储引擎的语句处理器所在包

import static com.google.common.base.Preconditions.checkNotNull; // 导入Google Guava的前置条件检查工具类，用于非空验证

import com.scalar.db.api.Operation; // 导入ScalarDB核心操作接口，表示数据库操作（如Get、Put、Scan等）
import com.scalar.db.common.TableMetadataManager; // 导入表元数据管理器，用于获取表的元数据信息（如列名、数据类型等）
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings; // 导入FindBugs注解，用于抑制静态分析工具的警告
import javax.annotation.Nonnull; // 导入Java注解，标记参数或返回值不能为null

public class StatementHandler { // 语句处理器基类，负责处理ObjectStorage存储引擎的各种操作语句，提供通用的命名空间和表名获取功能
  protected final ObjectStorageWrapper wrapper; // ObjectStorage包装器实例，用于实际执行对象存储操作，是底层存储的访问接口
  protected final TableMetadataManager metadataManager; // 表元数据管理器实例，用于获取和管理表的元数据信息，确保操作符合表结构定义

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告：允许直接暴露可变的外部引用（wrapper和metadataManager）
  public StatementHandler(ObjectStorageWrapper wrapper, TableMetadataManager metadataManager) { // 构造函数，初始化语句处理器，接收ObjectStorage包装器和元数据管理器作为依赖
    this.wrapper = checkNotNull(wrapper); // 验证wrapper参数不为null，否则抛出NullPointerException，确保存储包装器可用
    this.metadataManager = checkNotNull(metadataManager); // 验证metadataManager参数不为null，否则抛出NullPointerException，确保元数据管理器可用
  }

  @Nonnull // 标记方法返回值不能为null，确保调用者获得有效的命名空间字符串
  protected String getNamespace(Operation operation) { // 从操作对象中提取命名空间（namespace）名称，用于定位数据所在的命名空间
    assert operation.forNamespace().isPresent(); // 断言操作对象包含命名空间信息，如果断言失败则抛出AssertionError，用于开发时验证
    return operation.forNamespace().get(); // 返回操作对象中的命名空间名称，用于构建存储路径或查询条件
  }

  @Nonnull // 标记方法返回值不能为null，确保调用者获得有效的表名字符串
  protected String getTable(Operation operation) { // 从操作对象中提取表名（table）名称，用于定位数据所在的表
    assert operation.forTable().isPresent(); // 断言操作对象包含表名信息，如果断言失败则抛出AssertionError，用于开发时验证
    return operation.forTable().get(); // 返回操作对象中的表名，用于构建存储路径或查询条件
  }
}