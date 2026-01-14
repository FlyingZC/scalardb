package com.scalar.db.exception.storage;

import com.google.common.collect.ImmutableList;
import com.scalar.db.api.Delete;
import com.scalar.db.api.Mutation;
import com.scalar.db.api.Put;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.List;

public class NoMutationException extends ExecutionException { // 表示没有执行任何变更操作的异常类，继承自ExecutionException，用于在需要执行变更操作但实际未执行任何变更时抛出

  private final List<? extends Mutation> mutations; // 存储导致异常的变更操作列表，使用泛型List存储Mutation或其子类对象，final修饰确保不可变性，在异常构造时初始化

  public NoMutationException( // 构造函数，仅包含错误消息和变更操作列表，用于创建无原因链的异常实例
      String message, @SuppressFBWarnings("EI_EXPOSE_REP2") List<? extends Mutation> mutations) { // 参数message为错误消息，mutations为导致异常的变更操作列表，@SuppressFBWarnings注解用于抑制FindBugs关于直接暴露可变内部状态的警告
    super(addMutationDetailsToMessage(message, mutations)); // 调用父类ExecutionException构造函数，传入经过增强的错误消息（包含变更操作详细信息）
    this.mutations = mutations; // 将传入的变更操作列表赋值给实例变量，保存异常上下文信息
  }

  public NoMutationException( // 构造函数，包含错误消息、变更操作列表和异常原因，用于创建带有异常链的异常实例
      String message, // 错误消息参数
      @SuppressFBWarnings("EI_EXPOSE_REP2") List<? extends Mutation> mutations, // 导致异常的变更操作列表参数，@SuppressFBWarnings注解抑制FindBugs警告
      Throwable cause) { // 导致当前异常的原始异常对象，用于构建异常链
    super(addMutationDetailsToMessage(message, mutations), cause); // 调用父类ExecutionException构造函数，传入增强的错误消息和原始异常对象
    this.mutations = mutations; // 将传入的变更操作列表赋值给实例变量，保存异常上下文信息
  }

  public List<? extends Mutation> getMutations() { // 获取器方法，返回导致异常的变更操作列表的不可变副本
    return ImmutableList.copyOf(mutations); // 使用Guava的ImmutableList.copyOf方法创建并返回mutations的不可变副本，防止外部调用者修改内部状态
  }

  private static String addMutationDetailsToMessage( // 静态私有辅助方法，用于将变更操作的详细信息格式化并追加到原始错误消息中
      String message, List<? extends Mutation> mutations) { // 参数message为原始错误消息，mutations为需要格式化的变更操作列表
    StringBuilder builder = new StringBuilder(message).append(". Mutations: ["); // 创建StringBuilder对象，初始化为原始消息并追加". Mutations: ["前缀，用于构建包含变更操作详情的完整错误消息

    boolean first = true; // 标记变量，用于控制是否在变更操作之间添加逗号分隔符，初始值为true表示第一个元素
    for (Mutation mutation : mutations) { // 遍历变更操作列表，逐个处理每个Mutation对象
      assert mutation.forFullTableName().isPresent(); // 断言验证：确保每个变更操作都包含完整的表名信息，如果不存在则抛出AssertionError
      assert mutation instanceof Put || mutation instanceof Delete; // 断言验证：确保变更操作类型只能是Put或Delete，其他类型将抛出AssertionError

      if (!first) { // 如果不是第一个变更操作
        builder.append(", "); // 在变更操作之间添加逗号和空格分隔符
      } else { // 如果是第一个变更操作
        first = false; // 将标记变量设置为false，后续元素将添加分隔符
      }
      builder // 使用链式调用构建变更操作的详细信息字符串
          .append("{Type: ") // 追加类型标识前缀
          .append(mutation.getClass().getSimpleName()) // 追加变更操作的类名（Put或Delete）
          .append(", Table: ") // 追加表名标识前缀
          .append(mutation.forFullTableName().get()) // 追加完整的表名（通过Optional.get()获取，因为前面已断言存在）
          .append(", Partition Key: ") // 追加分区键标识前缀
          .append(mutation.getPartitionKey()) // 追加分区键的字符串表示
          .append(", Clustering Key: ") // 追加聚类键标识前缀
          .append(mutation.getClusteringKey()) // 追加聚类键的字符串表示
          .append(", Condition: ") // 追加条件标识前缀
          .append(mutation.getCondition()) // 追加变更操作的条件（如果有）
          .append("}"); // 追加右大括号，结束当前变更操作的详细信息
    }

    return builder.append("]").toString(); // 追加右方括号并返回构建完成的完整错误消息字符串
  }
}
