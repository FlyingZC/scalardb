package com.scalar.db.storage.dynamo;

import static com.google.common.base.Preconditions.checkNotNull;

import com.scalar.db.api.Put;
import com.scalar.db.api.PutIf;
import com.scalar.db.api.PutIfExists;
import com.scalar.db.api.PutIfNotExists;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.common.CoreError;
import com.scalar.db.common.TableMetadataManager;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.exception.storage.NoMutationException;
import com.scalar.db.exception.storage.RetriableExecutionException;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import javax.annotation.concurrent.ThreadSafe;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;
import software.amazon.awssdk.services.dynamodb.model.DynamoDbException;
import software.amazon.awssdk.services.dynamodb.model.TransactionConflictException;
import software.amazon.awssdk.services.dynamodb.model.UpdateItemRequest;

/**
 * A handler class for put statements
 *
 * @author Yuji Ito
 */
@ThreadSafe
public class PutStatementHandler { // 处理Put操作的语句处理器类，负责将ScalarDB的Put操作转换为DynamoDB的UpdateItem请求，支持条件操作并处理异常
  private final DynamoDbClient client; // DynamoDB客户端，用于执行实际的DynamoDB操作
  private final TableMetadataManager metadataManager; // 表元数据管理器，用于获取表的元数据信息
  private final String namespacePrefix; // 命名空间前缀，用于在多租户环境中隔离不同租户的数据

  @SuppressFBWarnings("EI_EXPOSE_REP2")
  public PutStatementHandler( // 构造函数，初始化Put语句处理器
      DynamoDbClient client, // DynamoDB客户端参数
      TableMetadataManager metadataManager, // 表元数据管理器参数
      Optional<String> namespacePrefix) { // 可选的命名空间前缀参数
    this.client = checkNotNull(client); // 验证client不为空并赋值
    this.metadataManager = checkNotNull(metadataManager); // 验证metadataManager不为空并赋值
    this.namespacePrefix = namespacePrefix.orElse(""); // 获取命名空间前缀，如果不存在则使用空字符串
  }

  public void handle(Put put) throws ExecutionException { // 处理Put操作的公共入口方法，将Put操作转换为DynamoDB请求并执行
    TableMetadata tableMetadata = metadataManager.getTableMetadata(put); // 从元数据管理器获取Put操作对应的表元数据
    put = copyAndAppendNamespacePrefix(put); // 复制Put对象并追加命名空间前缀

    try { // 开始执行Put操作
      execute(put, tableMetadata); // 调用内部执行方法处理Put操作
    } catch (ConditionalCheckFailedException e) { // 捕获条件检查失败异常
      throw new NoMutationException( // 抛出无变更异常，表示条件未满足导致操作未执行
          CoreError.NO_MUTATION_APPLIED.buildMessage(), Collections.singletonList(put), e); // 构建异常消息并包含Put操作信息
    } catch (TransactionConflictException e) { // 捕获事务冲突异常
      throw new RetriableExecutionException( // 抛出可重试的执行异常
          CoreError.DYNAMO_TRANSACTION_CONFLICT_OCCURRED_IN_MUTATION.buildMessage(e.getMessage()), // 构建事务冲突消息
          e); // 包含原始异常
    } catch (DynamoDbException e) { // 捕获DynamoDB通用异常
      throw new ExecutionException( // 抛出执行异常
          CoreError.DYNAMO_ERROR_OCCURRED_IN_MUTATION.buildMessage(e.getMessage()), // 构建DynamoDB错误消息
          e); // 包含原始异常
    }
  }

  private void execute(Put put, TableMetadata tableMetadata) { // 内部执行方法，构建并执行UpdateItem请求
    DynamoMutation dynamoMutation = new DynamoMutation(put, tableMetadata); // 创建DynamoMutation对象，封装Put操作和元数据
    String expression; // 声明更新表达式变量
    String condition = null; // 声明条件表达式变量，默认为null
    Map<String, String> expressionAttributeNameMap; // 声明表达式属性名称映射变量
    Map<String, AttributeValue> bindMap; // 声明绑定值映射变量

    if (!put.getCondition().isPresent()) { // 如果Put操作没有条件
      expression = dynamoMutation.getUpdateExpressionWithKey(); // 获取包含主键的更新表达式
      expressionAttributeNameMap = dynamoMutation.getColumnMapWithKey(); // 获取包含主键的列名映射
      bindMap = dynamoMutation.getValueBindMapWithKey(); // 获取包含主键的值绑定映射
    } else if (put.getCondition().get() instanceof PutIfNotExists) { // 如果条件是PutIfNotExists（仅当不存在时插入）
      expression = dynamoMutation.getUpdateExpressionWithKey(); // 获取包含主键的更新表达式
      expressionAttributeNameMap = dynamoMutation.getColumnMapWithKey(); // 获取包含主键的列名映射
      bindMap = dynamoMutation.getValueBindMapWithKey(); // 获取包含主键的值绑定映射
      condition = dynamoMutation.getIfNotExistsCondition(); // 获取不存在条件表达式
    } else if (put.getCondition().get() instanceof PutIfExists) { // 如果条件是PutIfExists（仅当存在时更新）
      expression = dynamoMutation.getUpdateExpression(); // 获取更新表达式（不包含主键）
      condition = dynamoMutation.getIfExistsCondition(); // 获取存在条件表达式
      expressionAttributeNameMap = dynamoMutation.getColumnMap(); // 获取列名映射（不包含主键）
      bindMap = dynamoMutation.getValueBindMap(); // 获取值绑定映射（不包含主键）
    } else { // 其他情况，即PutIf（带自定义条件的更新）
      assert put.getCondition().get() instanceof PutIf; // 断言条件是PutIf类型
      expression = dynamoMutation.getUpdateExpression(); // 获取更新表达式
      condition = dynamoMutation.getIfExistsCondition() + " AND " + dynamoMutation.getCondition(); // 组合存在条件和自定义条件
      expressionAttributeNameMap = dynamoMutation.getColumnMap(); // 获取列名映射
      expressionAttributeNameMap.putAll(dynamoMutation.getConditionColumnMap()); // 将条件列名映射合并到表达式属性名映射中
      bindMap = dynamoMutation.getConditionBindMap(); // 获取条件值绑定映射
      bindMap.putAll(dynamoMutation.getValueBindMap()); // 将值绑定映射合并到条件绑定映射中
    }

    client.updateItem( // 调用DynamoDB客户端执行UpdateItem操作
        UpdateItemRequest.builder() // 开始构建UpdateItem请求
            .tableName(dynamoMutation.getTableName()) // 设置表名
            .key(dynamoMutation.getKeyMap()) // 设置主键映射
            .updateExpression(expression) // 设置更新表达式
            .conditionExpression(condition) // 设置条件表达式
            .expressionAttributeValues(bindMap) // 设置表达式属性值绑定
            .expressionAttributeNames(expressionAttributeNameMap) // 设置表达式属性名称映射
            .build()); // 构建并执行请求
  }

  private Put copyAndAppendNamespacePrefix(Put put) { // 复制Put对象并追加命名空间前缀的私有方法
    assert put.forNamespace().isPresent(); // 断言Put对象包含命名空间信息
    return Put.newBuilder(put).namespace(namespacePrefix + put.forNamespace().get()).build(); // 使用构建器模式创建新的Put对象，在原命名空间前添加前缀
  }
}
