package com.scalar.db.storage.dynamo; // DynamoDB存储实现的条件表达式构建器所在包

import com.scalar.db.api.ConditionalExpression; // 导入条件表达式接口，用于表示条件判断逻辑
import com.scalar.db.api.DeleteIf; // 导入删除操作的条件接口，用于DeleteIf条件
import com.scalar.db.api.DeleteIfExists; // 导入删除操作的条件接口，用于DeleteIfExists条件
import com.scalar.db.api.MutationConditionVisitor; // 导入变更条件访问者接口，用于访问不同类型的变更条件
import com.scalar.db.api.PutIf; // 导入Put操作的条件接口，用于PutIf条件
import com.scalar.db.api.PutIfExists; // 导入Put操作的条件接口，用于PutIfExists条件
import com.scalar.db.api.PutIfNotExists; // 导入Put操作的条件接口，用于PutIfNotExists条件
import com.scalar.db.api.UpdateIf; // 导入Update操作的条件接口，用于UpdateIf条件
import com.scalar.db.api.UpdateIfExists; // 导入Update操作的条件接口，用于UpdateIfExists条件
import java.util.ArrayList; // 导入ArrayList类，用于存储条件表达式字符串列表
import java.util.Arrays; // 导入Arrays类，用于创建不可变的列表
import java.util.List; // 导入List接口，用于定义列表类型
import javax.annotation.Nonnull; // 导入Nonnull注解，用于标记方法返回值不为null
import javax.annotation.concurrent.NotThreadSafe; // 导入NotThreadSafe注解，标记该类不是线程安全的

/**
 * A builder to make a query statement for a stored procedure of Cosmos DB from conditions // 从条件构建Cosmos DB存储过程查询语句的构建器（注意：虽然注释提到Cosmos DB，但此类在dynamo包下，实际用于DynamoDB）
 *
 * @author Yuji Ito // 作者信息
 */
@NotThreadSafe // 标记该类不是线程安全的，多线程环境下需要外部同步
public class ConditionExpressionBuilder implements MutationConditionVisitor { // 条件表达式构建器类，实现了MutationConditionVisitor接口，用于访问和构建各种变更条件的表达式
  private final List<String> expressions; // 存储条件表达式字符串的列表，用于收集所有条件
  private final String columnNameAlias; // 列名别名前缀，用于在存储过程中引用列名
  private final String valueAlias; // 值别名前缀，用于在存储过程中引用值
  private int index; // 当前条件的索引计数器，用于为每个条件生成唯一的列名和值别名

  public ConditionExpressionBuilder(String columnNameAlias, String valueAlias) { // 构造函数，初始化条件表达式构建器，接收列名别名和值别名前缀
    this.expressions = new ArrayList<>(); // 初始化条件表达式列表为空的ArrayList
    this.columnNameAlias = columnNameAlias; // 保存列名别名前缀
    this.valueAlias = valueAlias; // 保存值别名前缀
    this.index = 0; // 初始化索引计数器为0
  }

  @Nonnull // 标注返回值不为null
  public String build() { // 构建最终的查询语句方法，将所有条件表达式用AND连接
    return String.join(" AND ", expressions); // 使用空格和AND连接所有条件表达式，返回完整的条件字符串
  }

  /**
   * Adds {@code PutIf}-specific conditions to the query // 将PutIf特定条件添加到查询中
   *
   * @param condition {@code PutIf} condition // PutIf条件对象
   */
  @Override // 重写接口方法
  public void visit(PutIf condition) { // 访问PutIf条件的方法，用于处理PutIf类型的条件
    condition.getExpressions().forEach(e -> expressions.add(createConditionWith(e))); // 遍历PutIf条件中的所有表达式，为每个表达式创建条件并添加到表达式列表中
  }

  /**
   * Adds {@code PutIfExists}-specific conditions to the query // 将PutIfExists特定条件添加到查询中
   *
   * @param condition {@code PutIfExists} condition // PutIfExists条件对象
   */
  @Override // 重写接口方法
  public void visit(PutIfExists condition) { // 访问PutIfExists条件的方法，用于处理PutIfExists类型的条件
    // nothing to do // 不需要做任何操作，PutIfExists条件在DynamoDB中不需要额外的条件表达式
  }

  /**
   * Adds {@code PutIfNotExists}-specific conditions to the query // 将PutIfNotExists特定条件添加到查询中
   *
   * @param condition {@code PutIfNotExists} condition // PutIfNotExists条件对象
   */
  @Override // 重写接口方法
  public void visit(PutIfNotExists condition) { // 访问PutIfNotExists条件的方法，用于处理PutIfNotExists类型的条件
    // nothing to do // 不需要做任何操作，PutIfNotExists条件在DynamoDB中不需要额外的条件表达式
  }

  /**
   * Adds {@code DeleteIf}-specific conditions to the query // 将DeleteIf特定条件添加到查询中
   *
   * @param condition {@code DeleteIf} condition // DeleteIf条件对象
   */
  @Override // 重写接口方法
  public void visit(DeleteIf condition) { // 访问DeleteIf条件的方法，用于处理DeleteIf类型的条件
    condition.getExpressions().forEach(e -> expressions.add(createConditionWith(e))); // 遍历DeleteIf条件中的所有表达式，为每个表达式创建条件并添加到表达式列表中
  }

  /**
   * Adds {@code DeleteIfExists}-specific conditions to the query // 将DeleteIfExists特定条件添加到查询中
   *
   * @param condition {@code DeleteIfExists} condition // DeleteIfExists条件对象
   */
  @Override // 重写接口方法
  public void visit(DeleteIfExists condition) { // 访问DeleteIfExists条件的方法，用于处理DeleteIfExists类型的条件
    // nothing to do // 不需要做任何操作，DeleteIfExists条件在DynamoDB中不需要额外的条件表达式
  }

  private String createConditionWith(ConditionalExpression e) { // 根据条件表达式创建DynamoDB条件字符串的私有方法
    List<String> elements; // 声明用于存储条件元素的列表

    String columnName = columnNameAlias + index; // 生成当前条件的列名别名，使用别名前缀加索引
    String value = valueAlias + index; // 生成当前条件的值别名，使用别名前缀加索引
    switch (e.getOperator()) { // 根据条件表达式的操作符类型进行分支处理
      case EQ: // 等于操作符的情况
        elements = Arrays.asList(columnName, "=", value); // 创建等于条件的元素列表：列名 等于 值
        break; // 跳出switch语句
      case NE: // 不等于操作符的情况
        elements = Arrays.asList("NOT", columnName, "=", value); // 创建不等于条件的元素列表：NOT 列名 等于 值
        break; // 跳出switch语句
      case GT: // 大于操作符的情况
        elements = Arrays.asList(columnName, ">", value); // 创建大于条件的元素列表：列名 大于 值
        break; // 跳出switch语句
      case GTE: // 大于等于操作符的情况
        elements = Arrays.asList(columnName, ">=", value); // 创建大于等于条件的元素列表：列名 大于等于 值
        break; // 跳出switch语句
      case LT: // 小于操作符的情况
        elements = Arrays.asList(columnName, "<", value); // 创建小于条件的元素列表：列名 小于 值
        break; // 跳出switch语句
      case LTE: // 小于等于操作符的情况
        elements = Arrays.asList(columnName, "<=", value); // 创建小于等于条件的元素列表：列名 小于等于 值
        break; // 跳出switch语句
      case IS_NULL: // 为空操作符的情况
        elements = // 创建为空条件的元素列表：(属性不存在 或 列名等于值)
            Arrays.asList(
                "(attribute_not_exists(" + columnName + ")", "OR", columnName, "=", value + ")");
        break; // 跳出switch语句
      case IS_NOT_NULL: // 不为空操作符的情况
        elements = // 创建不为空条件的元素列表：(属性存在 且 NOT 列名等于值)
            Arrays.asList(
                "(attribute_exists(" + columnName + ")",
                "AND",
                "NOT",
                columnName,
                "=",
                value + ")");
        break; // 跳出switch语句
      default: // 默认情况，处理未知操作符
        throw new AssertionError(); // 抛出断言错误，表示遇到了不支持的操作符
    } // switch语句结束
    index++; // 索引计数器递增，为下一个条件准备新的索引

    return String.join(" ", elements); // 用空格连接所有元素，返回完整的条件字符串
  }

  @Override // 重写接口方法
  public void visit(UpdateIf condition) { // 访问UpdateIf条件的方法，用于处理UpdateIf类型的条件
    throw new AssertionError("UpdateIf is not supported"); // 抛出断言错误，表示UpdateIf条件不被支持
  }

  @Override // 重写接口方法
  public void visit(UpdateIfExists condition) { // 访问UpdateIfExists条件的方法，用于处理UpdateIfExists类型的条件
    throw new AssertionError("UpdateIfExists is not supported"); // 抛出断言错误，表示UpdateIfExists条件不被支持
  } // 类定义结束
} // 文件结束