package com.scalar.db.storage.objectstorage; // 定义包名，表示该类属于对象存储模块中的操作检查器子包

import com.scalar.db.api.Delete; // 导入删除操作API类，用于处理删除请求
import com.scalar.db.api.Get; // 导入获取操作API类，用于处理单条记录查询请求
import com.scalar.db.api.Operation; // 导入操作基类API，是所有数据库操作的抽象父类
import com.scalar.db.api.Put; // 导入插入操作API类，用于处理插入或更新请求
import com.scalar.db.api.Scan; // 导入扫描操作API类，用于处理范围查询请求
import com.scalar.db.common.CoreError; // 导入核心错误定义类，包含标准化的错误消息模板
import com.scalar.db.common.StorageInfoProvider; // 导入存储信息提供者接口，用于获取存储系统的元数据信息
import com.scalar.db.common.TableMetadataManager; // 导入表元数据管理器，用于管理表的元数据信息
import com.scalar.db.common.checker.OperationChecker; // 导入操作检查器基类，作为本类的父类提供基础检查功能
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类，包含数据库连接和行为的配置参数
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常类，表示存储操作执行过程中发生的错误
import com.scalar.db.io.BigIntColumn; // 导入大整数列类，用于处理64位整数类型的数据列
import com.scalar.db.io.BlobColumn; // 导入二进制大对象列类，用于处理二进制数据类型的数据列
import com.scalar.db.io.BooleanColumn; // 导入布尔列类，用于处理布尔类型的数据列
import com.scalar.db.io.ColumnVisitor; // 导入列访问者接口，用于对不同类型的数据列进行类型安全的访问操作
import com.scalar.db.io.DateColumn; // 导入日期列类，用于处理日期类型的数据列
import com.scalar.db.io.DoubleColumn; // 导入双精度浮点列类，用于处理双精度浮点数类型的数据列
import com.scalar.db.io.FloatColumn; // 导入单精度浮点列类，用于处理单精度浮点数类型的数据列
import com.scalar.db.io.IntColumn; // 导入整数列类，用于处理32位整数类型的数据列
import com.scalar.db.io.TextColumn; // 导入文本列类，用于处理字符串类型的数据列
import com.scalar.db.io.TimeColumn; // 导入时间列类，用于处理时间类型的数据列
import com.scalar.db.io.TimestampColumn; // 导入时间戳列类，用于处理时间戳类型的数据列
import com.scalar.db.io.TimestampTZColumn; // 导入带时区的时间戳列类，用于处理带时区信息的时间戳类型数据列

public class ObjectStorageOperationChecker extends OperationChecker { // 对象存储操作检查器类，继承自通用操作检查器，专门用于验证对象存储环境下的数据库操作合法性，确保操作符合对象存储的特殊约束条件
  private static final char[] ILLEGAL_CHARACTERS_IN_PRIMARY_KEY = { // 定义主键中不允许出现的非法字符数组，这些字符会与对象存储的对象键命名规则冲突
    ObjectStorageUtils.OBJECT_KEY_DELIMITER, ObjectStorageUtils.CONCATENATED_KEY_DELIMITER, // 包含对象键分隔符和连接键分隔符，这两个字符用于构建对象存储的对象键名
  };

  private static final ColumnVisitor PRIMARY_KEY_COLUMN_CHECKER = // 定义主键列检查器，使用访问者模式对主键列进行类型特定的验证检查
      new ColumnVisitor() { // 创建匿名内部类实现ColumnVisitor接口，用于处理不同类型的主键列检查逻辑
        @Override
        public void visit(BooleanColumn column) {} // 访问布尔类型列时无需特殊检查，因为布尔值不会包含非法字符

        @Override
        public void visit(IntColumn column) {} // 访问整数类型列时无需特殊检查，因为整数值不会包含非法字符

        @Override
        public void visit(BigIntColumn column) {} // 访问大整数类型列时无需特殊检查，因为大整数值不会包含非法字符

        @Override
        public void visit(FloatColumn column) {} // 访问单精度浮点数列时无需特殊检查，因为浮点数值不会包含非法字符

        @Override
        public void visit(DoubleColumn column) {} // 访问双精度浮点数列时无需特殊检查，因为浮点数值不会包含非法字符

        @Override
        public void visit(TextColumn column) { // 访问文本类型列时需要检查，因为字符串可能包含与对象存储键名冲突的非法字符
          String value = column.getTextValue(); // 获取文本列的字符串值
          assert value != null; // 断言值不为空，确保后续检查的安全性

          for (char illegalCharacter : ILLEGAL_CHARACTERS_IN_PRIMARY_KEY) { // 遍历所有非法字符，检查字符串值中是否包含任何一个
            if (value.indexOf(illegalCharacter) != -1) { // 如果字符串中包含非法字符，则抛出异常
              throw new IllegalArgumentException( // 抛出非法参数异常，阻止该操作继续执行
                  CoreError.OBJECT_STORAGE_PRIMARY_KEY_CONTAINS_ILLEGAL_CHARACTER.buildMessage( // 构建标准化的错误消息，包含列名和违规值
                      column.getName(), value)); // 传递列名和实际的字符串值到错误消息中
            }
          }
        }

        @Override
        public void visit(BlobColumn column) {} // 访问二进制大对象列时无需特殊检查，因为二进制数据不会作为对象键的一部分

        @Override
        public void visit(DateColumn column) {} // 访问日期列时无需特殊检查，因为日期值不会包含非法字符

        @Override
        public void visit(TimeColumn column) {} // 访问时间列时无需特殊检查，因为时间值不会包含非法字符

        @Override
        public void visit(TimestampColumn column) {} // 访问时间戳列时无需特殊检查，因为时间戳值不会包含非法字符

        @Override
        public void visit(TimestampTZColumn column) {} // 访问带时区的时间戳列时无需特殊检查，因为时间戳值不会包含非法字符
      };

  public ObjectStorageOperationChecker( // 构造函数，初始化对象存储操作检查器实例
      DatabaseConfig databaseConfig, // 数据库配置参数，包含连接信息和行为配置
      TableMetadataManager metadataManager, // 表元数据管理器，用于获取表的元数据信息进行验证
      StorageInfoProvider storageInfoProvider) { // 存储信息提供者，用于获取存储系统的相关信息
    super(databaseConfig, metadataManager, storageInfoProvider); // 调用父类OperationChecker的构造函数进行初始化
  }

  @Override
  public void check(Get get) throws ExecutionException { // 重写检查Get操作的方法，验证获取操作的合法性
    super.check(get); // 调用父类的通用检查逻辑，验证基本操作约束
    checkPrimaryKey(get); // 执行对象存储特有的主键检查，确保主键值不包含非法字符
  }

  @Override
  public void check(Scan scan) throws ExecutionException { // 重写检查Scan操作的方法，验证扫描操作的合法性
    super.check(scan); // 调用父类的通用检查逻辑，验证基本操作约束
    checkPrimaryKey(scan); // 执行对象存储特有的主键检查，确保主键值不包含非法字符
    scan.getStartClusteringKey() // 获取扫描操作的起始聚类键，用于范围查询的起始边界
        .ifPresent( // 如果存在起始聚类键，则执行后续检查逻辑
            c -> c.getColumns().forEach(column -> column.accept(PRIMARY_KEY_COLUMN_CHECKER))); // 遍历起始聚类键的所有列，使用主键列检查器验证每个列值
    scan.getEndClusteringKey() // 获取扫描操作的结束聚类键，用于范围查询的结束边界
        .ifPresent( // 如果存在结束聚类键，则执行后续检查逻辑
            c -> c.getColumns().forEach(column -> column.accept(PRIMARY_KEY_COLUMN_CHECKER))); // 遍历结束聚类键的所有列，使用主键列检查器验证每个列值
  }

  @Override
  public void check(Put put) throws ExecutionException { // 重写检查Put操作的方法，验证插入或更新操作的合法性
    super.check(put); // 调用父类的通用检查逻辑，验证基本操作约束
    checkPrimaryKey(put); // 执行对象存储特有的主键检查，确保主键值不包含非法字符
  }

  @Override
  public void check(Delete delete) throws ExecutionException { // 重写检查Delete操作的方法，验证删除操作的合法性
    super.check(delete); // 调用父类的通用检查逻辑，验证基本操作约束
    checkPrimaryKey(delete); // 执行对象存储特有的主键检查，确保主键值不包含非法字符
  }

  private void checkPrimaryKey(Operation operation) { // 私有方法，检查操作的主键是否包含非法字符
    operation
        .getPartitionKey() // 获取操作的分区键，用于确定数据在存储中的物理位置
        .getColumns() // 获取分区键的所有列
        .forEach(column -> column.accept(PRIMARY_KEY_COLUMN_CHECKER)); // 遍历分区键的每一列，使用主键列检查器验证每个列值
    operation
        .getClusteringKey() // 获取操作的聚类键，用于在分区内部进行数据排序和范围查询
        .ifPresent( // 如果存在聚类键，则执行后续检查逻辑
            c -> c.getColumns().forEach(column -> column.accept(PRIMARY_KEY_COLUMN_CHECKER))); // 遍历聚类键的所有列，使用主键列检查器验证每个列值
  }
}
