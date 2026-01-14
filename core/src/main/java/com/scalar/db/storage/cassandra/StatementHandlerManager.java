package com.scalar.db.storage.cassandra;

import com.scalar.db.api.Delete;
import com.scalar.db.api.Get;
import com.scalar.db.api.MutationCondition;
import com.scalar.db.api.Operation;
import com.scalar.db.api.Put;
import com.scalar.db.api.PutIf;
import com.scalar.db.api.PutIfExists;
import com.scalar.db.api.Scan;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.ThreadSafe;

/**
 * A manager for all the statements
 *
 * @author Hiroyui Yamada
 */
@ThreadSafe // 线程安全注解，表示该类是线程安全的，可以在多线程环境下安全使用
public class StatementHandlerManager { // 语句处理器管理类，负责管理Cassandra的各种语句处理器（Select、Insert、Update、Delete），采用线程安全设计，提供统一的处理器获取接口
  private final SelectStatementHandler select; // Select查询语句处理器，用于处理Get和Scan操作，处理Cassandra的SELECT查询
  private final InsertStatementHandler insert; // Insert插入语句处理器，用于处理无条件的Put操作，执行Cassandra的INSERT语句
  private final UpdateStatementHandler update; // Update更新语句处理器，用于处理带条件的Put操作（如PutIf、PutIfExists），执行Cassandra的UPDATE语句
  private final DeleteStatementHandler delete; // Delete删除语句处理器，用于处理Delete操作，执行Cassandra的DELETE语句

  private StatementHandlerManager(Builder builder) { // 私有构造函数，通过Builder模式创建实例，确保所有必需的处理器都被正确初始化
    this.select = builder.select; // 从Builder中获取Select语句处理器
    this.insert = builder.insert; // 从Builder中获取Insert语句处理器
    this.update = builder.update; // 从Builder中获取Update语句处理器
    this.delete = builder.delete; // 从Builder中获取Delete语句处理器
  }

  @SuppressFBWarnings("EI_EXPOSE_REP") // 抑制FindBugs警告：允许暴露内部引用，因为返回的处理器是不可变的且线程安全的
  @Nonnull // 非空注解，确保返回值不为null
  public SelectStatementHandler select() { // 获取Select语句处理器的方法，用于处理Get和Scan查询操作
    return select; // 返回Select语句处理器实例
  }

  @SuppressFBWarnings("EI_EXPOSE_REP") // 抑制FindBugs警告：允许暴露内部引用，因为返回的处理器是不可变的且线程安全的
  @Nonnull // 非空注解，确保返回值不为null
  public InsertStatementHandler insert() { // 获取Insert语句处理器的方法，用于处理无条件的Put插入操作
    return insert; // 返回Insert语句处理器实例
  }

  @SuppressFBWarnings("EI_EXPOSE_REP") // 抑制FindBugs警告：允许暴露内部引用，因为返回的处理器是不可变的且线程安全的
  @Nonnull // 非空注解，确保返回值不为null
  public UpdateStatementHandler update() { // 获取Update语句处理器的方法，用于处理带条件的Put更新操作
    return update; // 返回Update语句处理器实例
  }

  @SuppressFBWarnings("EI_EXPOSE_REP") // 抑制FindBugs警告：允许暴露内部引用，因为返回的处理器是不可变的且线程安全的
  @Nonnull // 非空注解，确保返回值不为null
  public DeleteStatementHandler delete() { // 获取Delete语句处理器的方法，用于处理Delete删除操作
    return delete; // 返回Delete语句处理器实例
  }

  @Nonnull // 非空注解，确保返回值不为null
  public StatementHandler get(Operation operation) { // 根据操作类型获取对应的语句处理器，这是核心路由方法，将ScalarDB操作映射到Cassandra语句处理器
    if (operation instanceof Get || operation instanceof Scan) { // 判断操作是否为Get或Scan查询操作
      return select(); // 对于查询操作，返回Select语句处理器
    } else if (operation instanceof Put) { // 判断操作是否为Put操作
      MutationCondition condition = ((Put) operation).getCondition().orElse(null); // 获取Put操作的条件，如果无条件则返回null
      if (condition instanceof PutIf || condition instanceof PutIfExists) { // 判断条件是否为PutIf或PutIfExists（条件更新）
        return update(); // 对于条件Put操作，返回Update语句处理器
      } else { // 无条件Put操作
        return insert(); // 对于无条件Put操作，返回Insert语句处理器
      }
    } else if (operation instanceof Delete) { // 判断操作是否为Delete操作
      return delete(); // 对于Delete操作，返回Delete语句处理器
    }
    // never comes here usually // 正常情况下不会执行到这里，因为所有操作类型都已处理
    throw new AssertionError("Unexpected operation was given: " + operation); // 如果遇到未知的操作类型，抛出断言错误
  }

  @Nonnull // 非空注解，确保返回值不为null
  public static StatementHandlerManager.Builder builder() { // 创建Builder实例的静态工厂方法，用于构建StatementHandlerManager对象
    return new StatementHandlerManager.Builder(); // 返回一个新的Builder实例
  }

  public static class Builder { // Builder内部类，采用建造者模式构建StatementHandlerManager实例，支持链式调用
    private SelectStatementHandler select; // Select语句处理器，用于构建StatementHandlerManager
    private InsertStatementHandler insert; // Insert语句处理器，用于构建StatementHandlerManager
    private UpdateStatementHandler update; // Update语句处理器，用于构建StatementHandlerManager
    private DeleteStatementHandler delete; // Delete语句处理器，用于构建StatementHandlerManager

    @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告：允许存储外部引用，因为处理器是不可变的且线程安全的
    public Builder select(SelectStatementHandler select) { // 设置Select语句处理器的方法，支持链式调用
      this.select = select; // 保存Select语句处理器
      return this; // 返回Builder实例，支持链式调用
    }

    @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告：允许存储外部引用，因为处理器是不可变的且线程安全的
    public Builder insert(InsertStatementHandler insert) { // 设置Insert语句处理器的方法，支持链式调用
      this.insert = insert; // 保存Insert语句处理器
      return this; // 返回Builder实例，支持链式调用
    }

    @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告：允许存储外部引用，因为处理器是不可变的且线程安全的
    public Builder update(UpdateStatementHandler update) { // 设置Update语句处理器的方法，支持链式调用
      this.update = update; // 保存Update语句处理器
      return this; // 返回Builder实例，支持链式调用
    }

    @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制FindBugs警告：允许存储外部引用，因为处理器是不可变的且线程安全的
    public Builder delete(DeleteStatementHandler delete) { // 设置Delete语句处理器的方法，支持链式调用
      this.delete = delete; // 保存Delete语句处理器
      return this; // 返回Builder实例，支持链式调用
    }

    public StatementHandlerManager build() { // 构建StatementHandlerManager实例的方法，在调用前必须设置所有处理器
      if (select == null || insert == null || update == null || delete == null) { // 验证所有处理器是否都已设置
        throw new IllegalStateException("Please set all the statement handlers"); // 如果有处理器未设置，抛出非法状态异常
      }
      return new StatementHandlerManager(this); // 返回构建完成的StatementHandlerManager实例
    }
  }
}