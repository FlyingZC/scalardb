package com.scalar.db.storage.dynamo; // DynamoDB存储实现的包路径

import com.scalar.db.api.ConditionalExpression; // 条件表达式接口，用于定义操作条件
import com.scalar.db.api.Delete; // 删除操作接口
import com.scalar.db.api.Mutation; // 变更操作接口，Put和Delete的父类
import com.scalar.db.api.Put; // 插入/更新操作接口
import com.scalar.db.api.TableMetadata; // 表元数据接口，包含表结构信息
import com.scalar.db.common.CoreError; // 核心错误定义，包含错误消息模板
import com.scalar.db.common.StorageInfoProvider; // 存储信息提供者接口
import com.scalar.db.common.TableMetadataManager; // 表元数据管理器
import com.scalar.db.common.checker.ColumnChecker; // 列检查器，用于验证列数据
import com.scalar.db.common.checker.OperationChecker; // 操作检查器基类，提供通用操作验证逻辑
import com.scalar.db.config.DatabaseConfig; // 数据库配置类
import com.scalar.db.exception.storage.ExecutionException; // 执行异常类
import com.scalar.db.io.DataType; // 数据类型枚举
import javax.annotation.concurrent.ThreadSafe; // 线程安全注解

@ThreadSafe // 标记此类为线程安全，可以在多线程环境下安全使用
public class DynamoOperationChecker extends OperationChecker { // DynamoDB操作检查器，继承自OperationChecker，专门负责验证DynamoDB特定的操作约束和规则
  public DynamoOperationChecker( // 构造函数，初始化DynamoDB操作检查器
      DatabaseConfig databaseConfig, // 数据库配置参数，包含连接信息和其他配置项
      TableMetadataManager metadataManager, // 表元数据管理器，用于获取表的元数据信息
      StorageInfoProvider storageInfoProvider) { // 存储信息提供者，用于获取存储相关的信息
    super(databaseConfig, metadataManager, storageInfoProvider); // 调用父类OperationChecker的构造函数，初始化通用检查逻辑
  }

  @Override
  public void check(Put put) throws ExecutionException { // 检查Put操作的有效性，验证DynamoDB特定的约束条件
    super.check(put); // 调用父类的通用检查逻辑，验证基本的操作有效性
    TableMetadata metadata = getTableMetadata(put); // 获取Put操作对应的表元数据，用于后续的特定验证
    put.getColumns().values().stream() // 获取Put操作中的所有列值，转换为流进行处理
        .filter(column -> metadata.getSecondaryIndexNames().contains(column.getName())) // 过滤出属于二级索引的列
        .forEach( // 对每个二级索引列进行遍历处理
            column -> { // 对每个二级索引列执行检查逻辑
              if (!new ColumnChecker(metadata, true, false, true, false).check(column)) { // 使用ColumnChecker检查列是否为null或空，参数true表示允许null，false表示不允许空字符串，true表示检查索引列，false表示不检查主键列
                throw new IllegalArgumentException( // 如果检查失败，抛出非法参数异常
                    CoreError.DYNAMO_INDEX_COLUMN_CANNOT_BE_SET_TO_NULL_OR_EMPTY.buildMessage(put)); // 构建错误消息，提示DynamoDB二级索引列不能设置为null或空
              }
            }); // 结束forEach处理
    checkCondition(put, metadata); // 检查Put操作中的条件表达式，验证DynamoDB对布尔类型的条件操作限制
  }

  @Override
  public void check(Delete delete) throws ExecutionException { // 检查Delete操作的有效性，验证DynamoDB特定的约束条件
    super.check(delete); // 调用父类的通用检查逻辑，验证基本的操作有效性
    TableMetadata metadata = getTableMetadata(delete); // 获取Delete操作对应的表元数据，用于后续的特定验证
    checkCondition(delete, metadata); // 检查Delete操作中的条件表达式，验证DynamoDB对布尔类型的条件操作限制
  }

  private void checkCondition(Mutation mutation, TableMetadata metadata) { // 检查变更操作中的条件表达式，验证DynamoDB特定的条件操作限制
    if (!mutation.getCondition().isPresent()) { // 如果操作没有设置条件表达式
      return; // 直接返回，无需检查
    }
    for (ConditionalExpression expression : mutation.getCondition().get().getExpressions()) { // 遍历条件表达式中的所有表达式
      if (metadata.getColumnDataType(expression.getColumn().getName()) == DataType.BOOLEAN) { // 如果条件表达式涉及的列数据类型是布尔类型
        if (expression.getOperator() != ConditionalExpression.Operator.EQ // 检查操作符是否不等于等于
            && expression.getOperator() != ConditionalExpression.Operator.NE // 检查操作符是否不等于不等于
            && expression.getOperator() != ConditionalExpression.Operator.IS_NULL // 检查操作符是否不等于IS_NULL
            && expression.getOperator() != ConditionalExpression.Operator.IS_NOT_NULL) { // 检查操作符是否不等于IS_NOT_NULL
          throw new IllegalArgumentException( // 如果操作符不是DynamoDB支持的布尔类型操作符，抛出非法参数异常
              CoreError.DYNAMO_CONDITION_OPERATION_NOT_SUPPORTED_FOR_BOOLEAN_TYPE.buildMessage( // 构建错误消息，提示DynamoDB不支持布尔类型的条件操作
                  mutation)); // 传入操作对象作为错误消息的参数
        }
      }
    }
  }
}
