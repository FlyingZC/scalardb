package com.scalar.db.api;

import com.google.common.base.MoreObjects;
import com.scalar.db.common.CoreError;
import com.scalar.db.io.TextColumn;
import java.util.Objects;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.Immutable;

@Immutable // 表示该类是不可变类，线程安全
public class LikeExpression extends ConditionalExpression { // LIKE表达式类，继承自条件表达式，用于实现SQL的LIKE和NOT_LIKE操作符的匹配逻辑
  private static final String DEFAULT_ESCAPE_CHAR = "\\"; // 默认的转义字符，使用反斜杠
  private final String escape; // 转义字符字段，用于在LIKE模式中转义特殊字符（_、%、转义字符本身）

  /**
   * Constructs a {@code LikeExpression} with the specified column and operator. For the escape
   * character, the default one ("\\", i.e., backslash) is used.
   *
   * @param column a target text column used to compare
   * @param operator an operator used to compare the target text column. The operator must be either
   *     LIKE or NOT_LIKE.
   */
  LikeExpression(TextColumn column, Operator operator) { // 构造函数，使用默认转义字符（反斜杠）创建LIKE表达式
    this(column, operator, DEFAULT_ESCAPE_CHAR); // 调用三参数构造函数，传入默认转义字符
  }

  /**
   * Constructs a {@code LikeExpression} with the specified column, operator and escape character.
   * The escape character must be a string of a single character or an empty string. If an empty
   * string is specified, the escape character is disabled.
   *
   * @param column a target text column used to compare
   * @param operator an operator used to compare the target text column. The operator must be either
   *     LIKE or NOT_LIKE.
   * @param escape an escape character for the like operator
   */
  LikeExpression(TextColumn column, Operator operator, String escape) { // 构造函数，使用指定的列、操作符和转义字符创建LIKE表达式
    super(column, operator); // 调用父类ConditionalExpression的构造函数，初始化列和操作符
    check(column.getTextValue(), operator, escape); // 验证LIKE模式、操作符和转义字符的合法性
    this.escape = escape; // 设置转义字符字段
  }

  private void check(String pattern, Operator operator, String escape) { // 私有验证方法，检查LIKE模式、操作符和转义字符是否符合规范
    if (operator != Operator.LIKE && operator != Operator.NOT_LIKE) { // 检查操作符是否为LIKE或NOT_LIKE
      throw new IllegalArgumentException( // 如果不是，抛出非法参数异常
          CoreError.LIKE_CHECK_ERROR_OPERATOR_MUST_BE_LIKE_OR_NOT_LIKE.buildMessage(operator)); // 使用CoreError构建错误消息
    }

    if (escape == null || escape.length() > 1) { // 检查转义字符是否为null或长度大于1
      throw new IllegalArgumentException( // 如果是，抛出非法参数异常，要求转义字符必须是单个字符或空字符串
          CoreError
              .LIKE_CHECK_ERROR_ESCAPE_CHARACTER_MUST_BE_STRING_OF_SINGLE_CHARACTER_OR_EMPTY_STRING
              .buildMessage()); // 使用CoreError构建错误消息
    }

    if (pattern == null) { // 检查LIKE模式是否为null
      throw new IllegalArgumentException( // 如果是，抛出非法参数异常
          CoreError.LIKE_CHECK_ERROR_LIKE_PATTERN_MUST_NOT_BE_NULL.buildMessage()); // 使用CoreError构建错误消息
    }

    Character escapeChar = escape.isEmpty() ? null : escape.charAt(0); // 如果转义字符为空字符串则设为null，否则提取第一个字符作为转义符
    char[] chars = pattern.toCharArray(); // 将LIKE模式字符串转换为字符数组，便于逐字符分析
    for (int i = 0; i < chars.length; i++) { // 遍历模式字符串中的每个字符
      char c = chars[i]; // 获取当前位置的字符
      if (escapeChar != null && c == escapeChar && i + 1 < chars.length) { // 如果当前字符是转义字符且后面还有字符
        char nextChar = chars[++i]; // 获取转义字符后的下一个字符（跳过转义字符本身）
        if (nextChar != '_' && nextChar != '%' && nextChar != escapeChar) { // 检查转义字符后的字符是否为合法的可转义字符（_、%、转义符本身）
          throw new IllegalArgumentException( // 如果不是合法的可转义字符，抛出非法参数异常
              CoreError.LIKE_CHECK_ERROR_LIKE_PATTERN_MUST_NOT_INCLUDE_ONLY_ESCAPE_CHARACTER
                  .buildMessage()); // 使用CoreError构建错误消息，说明转义字符只能转义_、%或转义符本身
        }
      } else if (escapeChar != null && c == escapeChar) { // 如果当前字符是转义字符但已经是字符串末尾（后面没有字符）
        throw new IllegalArgumentException( // 抛出非法参数异常
            CoreError.LIKE_CHECK_ERROR_LIKE_PATTERN_MUST_NOT_END_WITH_ESCAPE_CHARACTER
                .buildMessage()); // 使用CoreError构建错误消息，说明LIKE模式不能以转义字符结尾
      }
    }
  }

  @Override
  public TextColumn getColumn() { // 重写父类方法，返回目标文本列
    return (TextColumn) super.getColumn(); // 调用父类方法获取列并强制转换为TextColumn类型
  }

  /**
   * Returns the escape character for LIKE operator.
   *
   * @return the escape character for LIKE operator
   */
  @Nonnull
  public String getEscape() { // 获取转义字符的方法，返回字符串形式的转义字符
    return escape; // 返回转义字符字段
  }

  /**
   * Indicates whether some other object is "equal to" this object. The other object is considered
   * equal if:
   *
   * <ul>
   *   <li>both super class instances are equal and
   *   <li>it is also an {@code LikeExpression} and
   *   <li>both instances have the same escape character.
   * </ul>
   *
   * @param o an object to be tested for equality
   * @return {@code true} if the other object is "equal to" this object otherwise {@code false}
   */
  @Override
  public boolean equals(Object o) { // 重写equals方法，判断两个LikeExpression对象是否相等
    if (!super.equals(o)) { // 首先调用父类的equals方法判断父类部分是否相等
      return false; // 如果父类部分不相等，直接返回false
    }
    if (o == this) { // 检查是否是同一个对象引用
      return true; // 如果是，返回true
    }
    if (!(o instanceof LikeExpression)) { // 检查对象是否是LikeExpression类型
      return false; // 如果不是，返回false
    }
    LikeExpression other = (LikeExpression) o; // 将对象强制转换为LikeExpression类型
    return escape.equals(other.escape); // 比较转义字符是否相等
  }

  @Override
  public int hashCode() { // 重写hashCode方法，与equals方法保持一致
    return Objects.hash(super.hashCode(), escape); // 使用Objects.hash方法组合父类hashCode和转义字符的hashCode
  }

  @Override
  public String toString() { // 重写toString方法，返回对象的字符串表示
    return MoreObjects.toStringHelper(this).add("escape", escape).toString(); // 使用Google Guava的MoreObjects工具类构建包含转义字符的字符串表示
  }
}