package com.scalar.db.storage.cosmos; // CosmoDB存储实现的mutate语句处理器抽象类所在的包

import com.azure.cosmos.CosmosClient; // Cosmos DB客户端，用于与Cosmos DB服务交互
import com.azure.cosmos.CosmosException; // Cosmos DB操作异常，包含状态码等错误信息
import com.scalar.db.api.Mutation; // ScalarDB的变更操作接口，包括Put、Delete、Update等
import com.scalar.db.api.TableMetadata; // 表元数据，包含表的分区键、聚类键和列定义
import com.scalar.db.common.CoreError; // ScalarDB核心错误定义，用于构建错误消息
import com.scalar.db.common.TableMetadataManager; // 表元数据管理器，负责缓存和获取表元数据
import com.scalar.db.exception.storage.ExecutionException; // 存储执行异常，表示操作执行失败
import com.scalar.db.exception.storage.NoMutationException; // 无变更异常，表示条件操作未满足条件
import com.scalar.db.exception.storage.RetriableExecutionException; // 可重试执行异常，表示操作可以重试
import java.util.ArrayList; // 动态数组列表，用于存储存储过程参数
import java.util.Collections; // 集合工具类，用于创建不可修改的单元素列表
import java.util.List; // 列表接口，用于存储存储过程参数
import javax.annotation.concurrent.ThreadSafe; // 线程安全注解，标记此类是线程安全的

/** An abstraction for handler classes for mutate statements */ // 用于处理mutate语句的处理器类的抽象
@ThreadSafe // 标记此类为线程安全的，可以在多线程环境中安全使用
public abstract class MutateStatementHandler extends StatementHandler { // CosmoDB的变更语句处理器抽象类，继承自StatementHandler，负责处理Put、Delete等变更操作
  private static final String MUTATION_STORED_PROCEDURE = "mutate.js"; // Cosmos DB存储过程文件名，用于在服务端执行原子性变更操作

  public MutateStatementHandler(CosmosClient client, TableMetadataManager metadataManager) { // 构造函数，初始化Cosmos客户端和元数据管理器
    super(client, metadataManager); // 调用父类StatementHandler的构造函数，初始化客户端和元数据管理器
  } // 构造函数结束

  /**
   * Executes the specified {@code Mutation} // 执行指定的变更操作
   *
   * @param mutation a {@code Mutation} to execute // 要执行的变更操作对象
   * @throws ExecutionException if the execution fails // 如果执行失败则抛出执行异常
   */ // JavaDoc注释结束
  public void handle(Mutation mutation) throws ExecutionException { // 处理变更操作的公共入口方法，捕获异常并转换为ScalarDB异常
    try { // 尝试执行变更操作
      execute(mutation); // 调用子类实现的execute方法执行具体的变更操作
    } catch (CosmosException e) { // 捕获Cosmos DB异常
      throwException(e, mutation); // 将Cosmos异常转换为ScalarDB异常并抛出
    } catch (RuntimeException e) { // 捕获其他运行时异常
      throw new ExecutionException( // 抛出执行异常
          CoreError.COSMOS_ERROR_OCCURRED_IN_MUTATION.buildMessage(e.getMessage()), e); // 使用核心错误构建器构建错误消息
    } // 异常处理结束
  } // handle方法结束

  abstract void execute(Mutation mutation) throws CosmosException, ExecutionException; // 抽象方法，由子类实现具体的变更操作执行逻辑

  protected void executeStoredProcedure(Mutation mutation, TableMetadata tableMetadata) // 执行Cosmos DB存储过程，用于原子性地执行变更操作
      throws CosmosException { // 可能抛出Cosmos异常
    CosmosMutation cosmosMutation = new CosmosMutation(mutation, tableMetadata); // 创建CosmosMutation对象，将ScalarDB的Mutation转换为Cosmos DB格式
    List<Object> args = new ArrayList<>(); // 创建参数列表，用于传递给存储过程
    args.add(1); // 添加版本号参数，值为1
    args.add(cosmosMutation.getMutationType().ordinal()); // 添加变更类型参数，使用序数表示
    args.add(cosmosMutation.makeRecord()); // 添加记录参数，包含变更的数据
    args.add(cosmosMutation.makeConditionalQuery()); // 添加条件查询参数，用于条件操作

    getContainer(mutation) // 获取Cosmos DB容器对象
        .getScripts() // 获取脚本管理器
        .getStoredProcedure(MUTATION_STORED_PROCEDURE) // 获取mutate.js存储过程
        .execute(args, cosmosMutation.getStoredProcedureOptions()); // 执行存储过程，传入参数和选项
  } // executeStoredProcedure方法结束

  private void throwException(CosmosException exception, Mutation mutation) // 根据Cosmos异常类型转换为对应的ScalarDB异常
      throws ExecutionException { // 可能抛出执行异常
    int statusCode = exception.getSubStatusCode(); // 获取Cosmos异常的子状态码

    if (statusCode == CosmosErrorCode.PRECONDITION_FAILED.get()) { // 如果状态码是前置条件失败（412）
      throw new NoMutationException( // 抛出无变更异常，表示条件操作未满足条件
          CoreError.NO_MUTATION_APPLIED.buildMessage(), // 构建错误消息
          Collections.singletonList(mutation), // 将变更操作包装为不可修改列表
          exception); // 传递原始异常
    } else if (statusCode == CosmosErrorCode.RETRY_WITH.get()) { // 如果状态码是重试（449）
      throw new RetriableExecutionException( // 抛出可重试执行异常
          CoreError.COSMOS_RETRY_WITH_ERROR_OCCURRED_IN_MUTATION.buildMessage( // 构建错误消息
              exception.getMessage()), // 传入异常消息
          exception); // 传递原始异常
    } // 条件判断结束

    throw new ExecutionException( // 对于其他异常，抛出通用执行异常
        CoreError.COSMOS_ERROR_OCCURRED_IN_MUTATION.buildMessage(exception.getMessage()), // 构建错误消息
        exception); // 传递原始异常
  } // throwException方法结束
} // MutateStatementHandler类结束
