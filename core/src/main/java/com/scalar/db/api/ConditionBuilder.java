package com.scalar.db.api;

import com.scalar.db.api.ConditionalExpression.Operator;
import com.scalar.db.common.CoreError;
import com.scalar.db.io.BigIntColumn;
import com.scalar.db.io.BlobColumn;
import com.scalar.db.io.BooleanColumn;
import com.scalar.db.io.Column;
import com.scalar.db.io.DateColumn;
import com.scalar.db.io.DoubleColumn;
import com.scalar.db.io.FloatColumn;
import com.scalar.db.io.IntColumn;
import com.scalar.db.io.TextColumn;
import com.scalar.db.io.TimeColumn;
import com.scalar.db.io.TimestampColumn;
import com.scalar.db.io.TimestampTZColumn;
import java.nio.ByteBuffer;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public class ConditionBuilder { // 条件构建器类，用于构建各种条件表达式（如PutIf、DeleteIf、UpdateIf等），提供流式API来创建复杂的条件组合

  /**
   * Returns a builder object for a PutIf condition.
   *
   * @param conditionalExpression a condition expression for a PutIf condition
   * @return a builder object
   */
  public static PutIfBuilder putIf(ConditionalExpression conditionalExpression) { // 创建PutIf条件构建器，用于链式构建多个条件表达式
    return new PutIfBuilder(conditionalExpression);
  }

  /**
   * Creates a PutIf condition with the specified conditional expressions.
   *
   * @param conditionalExpressions condition expressions for a PutIf condition
   * @return a PutIf condition
   */
  public static PutIf putIf(List<ConditionalExpression> conditionalExpressions) { // 直接创建PutIf条件对象，包含指定的条件表达式列表
    return new PutIf(conditionalExpressions);
  }

  /**
   * Creates a PutIfExists condition.
   *
   * @return a PutIfExists condition
   */
  public static PutIfExists putIfExists() { // 创建PutIfExists条件，表示仅在记录存在时执行Put操作
    return new PutIfExists();
  }

  /**
   * Creates a PutIfNotExists condition.
   *
   * @return a PutIfNotExists condition
   */
  public static PutIfNotExists putIfNotExists() { // 创建PutIfNotExists条件，表示仅在记录不存在时执行Put操作
    return new PutIfNotExists();
  }

  /**
   * Returns a builder object for a DeleteIf condition.
   *
   * @param conditionalExpression a condition expression for a DeleteIf condition
   * @return a builder object
   */
  public static DeleteIfBuilder deleteIf(ConditionalExpression conditionalExpression) { // 创建DeleteIf条件构建器，用于链式构建多个条件表达式
    return new DeleteIfBuilder(conditionalExpression);
  }

  /**
   * Creates a DeleteIf condition with the specified conditional expressions.
   *
   * @param conditionalExpressions condition expressions for a DeleteIf condition
   * @return a DeleteIf condition
   */
  public static DeleteIf deleteIf(List<ConditionalExpression> conditionalExpressions) { // 直接创建DeleteIf条件对象，包含指定的条件表达式列表
    return new DeleteIf(conditionalExpressions);
  }

  /**
   * Creates a DeleteIfExists condition.
   *
   * @return a DeleteIfExists condition
   */
  public static DeleteIfExists deleteIfExists() { // 创建DeleteIfExists条件，表示仅在记录存在时执行Delete操作
    return new DeleteIfExists();
  }

  /**
   * Returns a builder object for an UpdateIf condition.
   *
   * @param conditionalExpression a condition expression for an UpdateIf condition
   * @return a builder object
   */
  public static UpdateIfBuilder updateIf(ConditionalExpression conditionalExpression) { // 创建UpdateIf条件构建器，用于链式构建多个条件表达式
    return new UpdateIfBuilder(conditionalExpression);
  }

  /**
   * Creates an UpdateIf condition with the specified conditional expressions.
   *
   * @param conditionalExpressions condition expressions for an UpdateIf condition
   * @return an UpdateIf condition
   */
  public static UpdateIf updateIf(List<ConditionalExpression> conditionalExpressions) { // 直接创建UpdateIf条件对象，包含指定的条件表达式列表
    return new UpdateIf(conditionalExpressions);
  }

  /**
   * Creates an UpdateIfExists condition.
   *
   * @return an UpdateIfExists condition
   */
  public static UpdateIfExists updateIfExists() { // 创建UpdateIfExists条件，表示仅在记录存在时执行Update操作
    return new UpdateIfExists();
  }

  /**
   * Builds a conditional expression with the specified column and operator.
   *
   * <p>This method is primarily for internal use. Breaking changes can and will be introduced to
   * this method. Users should not depend on it.
   *
   * @param column a target column used to compare
   * @param operator an operator used to compare the target column
   * @return a conditional expression
   */
  public static ConditionalExpression buildConditionalExpression( // 内部方法：构建条件表达式，将列和操作符组合成条件表达式对象
      Column<?> column, Operator operator) {
    return new ConditionalExpression(column, operator);
  }

  /**
   * Builds a like expression with the specified column, operator, and escape character.
   *
   * <p>This method is primarily for internal use. Breaking changes can and will be introduced to
   * this method. Users should not depend on it.
   *
   * @param column a target text column used to compare
   * @param operator an operator used to compare the target column. The operator must be either LIKE
   *     or NOT_LIKE.
   * @param escape an escape character for the like operator
   * @return a conditional expression
   */
  public static ConditionalExpression buildLikeExpression( // 内部方法：构建LIKE表达式，用于文本列的模式匹配，支持转义字符
      TextColumn column, Operator operator, String escape) {
    return new LikeExpression(column, operator, escape);
  }

  /**
   * Returns a builder object for a condition expression for PutIf/DeleteIf
   *
   * @param columnName a column name for a condition expression
   * @return a builder object
   */
  public static ConditionalExpressionBuilder column(String columnName) { // 创建条件表达式构建器，通过列名开始构建条件表达式，支持多种数据类型和操作符
    return new ConditionalExpressionBuilder(columnName);
  }

  public static class ConditionalExpressionBuilder { // 条件表达式构建器内部类，提供流式API来构建单个条件表达式

    private final String columnName; // 目标列名，用于构建条件表达式

    private ConditionalExpressionBuilder(String columnName) { // 构造函数，初始化列名
      this.columnName = columnName;
    }

    /**
     * Creates an 'equal' conditional expression for a BOOLEAN value.
     *
     * @param value a BOOLEAN value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isEqualToBoolean(boolean value) { // 创建布尔类型相等的条件表达式
      return new ConditionalExpression(columnName, value, Operator.EQ);
    }

    /**
     * Creates an 'equal' conditional expression for an INT value.
     *
     * @param value an INT value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isEqualToInt(int value) { // 创建整数类型相等的条件表达式
      return new ConditionalExpression(columnName, value, Operator.EQ);
    }

    /**
     * Creates an 'equal' conditional expression for a BIGINT value.
     *
     * @param value a BIGINT value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isEqualToBigInt(long value) { // 创建长整型相等的条件表达式
      return new ConditionalExpression(columnName, value, Operator.EQ);
    }

    /**
     * Creates an 'equal' conditional expression for a FLOAT value.
     *
     * @param value a FLOAT value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isEqualToFloat(float value) { // 创建单精度浮点型相等的条件表达式
      return new ConditionalExpression(columnName, value, Operator.EQ);
    }

    /**
     * Creates an 'equal' conditional expression for a DOUBLE value.
     *
     * @param value a DOUBLE value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isEqualToDouble(double value) { // 创建双精度浮点型相等的条件表达式
      return new ConditionalExpression(columnName, value, Operator.EQ);
    }

    /**
     * Creates an 'equal' conditional expression for a TEXT value.
     *
     * @param value a TEXT value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isEqualToText(String value) { // 创建文本类型相等的条件表达式
      return new ConditionalExpression(columnName, value, Operator.EQ);
    }

    /**
     * Creates an 'equal' conditional expression for a BLOB value.
     *
     * @param value a BLOB value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isEqualToBlob(byte[] value) { // 创建二进制大对象（字节数组）相等的条件表达式
      return new ConditionalExpression(columnName, value, Operator.EQ);
    }

    /**
     * Creates an 'equal' conditional expression for a BLOB value.
     *
     * @param value a BLOB value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isEqualToBlob(ByteBuffer value) { // 创建二进制大对象（ByteBuffer）相等的条件表达式
      return new ConditionalExpression(columnName, value, Operator.EQ);
    }

    /**
     * Creates an 'equal' conditional expression for a DATE value.
     *
     * @param value a DATE value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isEqualToDate(LocalDate value) { // 创建日期类型相等的条件表达式
      return new ConditionalExpression(DateColumn.of(columnName, value), Operator.EQ);
    }

    /**
     * Creates an 'equal' conditional expression for a TIME value.
     *
     * @param value a TIME value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isEqualToTime(LocalTime value) { // 创建时间类型相等的条件表达式
      return new ConditionalExpression(TimeColumn.of(columnName, value), Operator.EQ);
    }

    /**
     * Creates an 'equal' conditional expression for a TIMESTAMP value.
     *
     * @param value a TIMESTAMP value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isEqualToTimestamp(LocalDateTime value) { // 创建时间戳类型（本地日期时间）相等的条件表达式
      return new ConditionalExpression(TimestampColumn.of(columnName, value), Operator.EQ);
    }

    /**
     * Creates an 'equal' conditional expression for a TIMESTAMPTZ value.
     *
     * @param value a TIMESTAMPTZ value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isEqualToTimestampTZ(Instant value) { // 创建带时区的时间戳类型相等的条件表达式
      return new ConditionalExpression(TimestampTZColumn.of(columnName, value), Operator.EQ);
    }

    /**
     * Creates a 'not equal' conditional expression for a BOOLEAN value.
     *
     * @param value a BOOLEAN value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isNotEqualToBoolean(boolean value) { // 创建布尔类型不相等的条件表达式
      return new ConditionalExpression(columnName, value, Operator.NE);
    }

    /**
     * Creates a 'not equal' conditional expression for an INT value.
     *
     * @param value an INT value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isNotEqualToInt(int value) { // 创建整数类型不相等的条件表达式
      return new ConditionalExpression(columnName, value, Operator.NE);
    }

    /**
     * Creates a 'not equal' conditional expression for a BIGINT value.
     *
     * @param value a BIGINT value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isNotEqualToBigInt(long value) { // 创建长整型不相等的条件表达式
      return new ConditionalExpression(columnName, value, Operator.NE);
    }

    /**
     * Creates a 'not equal' conditional expression for a FLOAT value.
     *
     * @param value a FLOAT value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isNotEqualToFloat(float value) { // 创建单精度浮点型不相等的条件表达式
      return new ConditionalExpression(columnName, value, Operator.NE);
    }

    /**
     * Creates a 'not equal' conditional expression for a DOUBLE value.
     *
     * @param value a DOUBLE value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isNotEqualToDouble(double value) { // 创建双精度浮点型不相等的条件表达式
      return new ConditionalExpression(columnName, value, Operator.NE);
    }

    /**
     * Creates a 'not equal' conditional expression for a TEXT value.
     *
     * @param value a TEXT value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isNotEqualToText(String value) { // 创建文本类型不相等的条件表达式
      return new ConditionalExpression(columnName, value, Operator.NE);
    }

    /**
     * Creates a 'not equal' conditional expression for a BLOB value.
     *
     * @param value a BLOB value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isNotEqualToBlob(byte[] value) { // 创建二进制大对象（字节数组）不相等的条件表达式
      return new ConditionalExpression(columnName, value, Operator.NE);
    }

    /**
     * Creates a 'not equal' conditional expression for a BLOB value.
     *
     * @param value a BLOB value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isNotEqualToBlob(ByteBuffer value) { // 创建二进制大对象（ByteBuffer）不相等的条件表达式
      return new ConditionalExpression(columnName, value, Operator.NE);
    }

    /**
     * Creates a 'not equal' conditional expression for a DATE value.
     *
     * @param value a DATE value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isNotEqualToDate(LocalDate value) { // 创建日期类型不相等的条件表达式
      return new ConditionalExpression(DateColumn.of(columnName, value), Operator.NE);
    }

    /**
     * Creates a 'not equal' conditional expression for a TIME value.
     *
     * @param value a TIME value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isNotEqualToTime(LocalTime value) { // 创建时间类型不相等的条件表达式
      return new ConditionalExpression(TimeColumn.of(columnName, value), Operator.NE);
    }

    /**
     * Creates a 'not equal' conditional expression for a TIMESTAMP value.
     *
     * @param value a TIMESTAMP value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isNotEqualToTimestamp(LocalDateTime value) { // 创建时间戳类型（本地日期时间）不相等的条件表达式
      return new ConditionalExpression(TimestampColumn.of(columnName, value), Operator.NE);
    }

    /**
     * Creates a 'not equal' conditional expression for a TIMESTAMPTZ value.
     *
     * @param value a TIMESTAMPTZ value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isNotEqualToTimestampTZ(Instant value) { // 创建带时区的时间戳类型不相等的条件表达式
      return new ConditionalExpression(TimestampTZColumn.of(columnName, value), Operator.NE);
    }

    /**
     * Creates a 'greater than' conditional expression for a BOOLEAN value.
     *
     * @param value a BOOLEAN value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isGreaterThanBoolean(boolean value) { // 创建布尔类型大于的条件表达式
      return new ConditionalExpression(columnName, value, Operator.GT);
    }

    /**
     * Creates a 'greater than' conditional expression for an INT value.
     *
     * @param value an INT value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isGreaterThanInt(int value) { // 创建整数类型大于的条件表达式
      return new ConditionalExpression(columnName, value, Operator.GT);
    }

    /**
     * Creates a 'greater than' conditional expression for a BIGINT value.
     *
     * @param value a BIGINT value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isGreaterThanBigInt(long value) { // 创建长整型大于的条件表达式
      return new ConditionalExpression(columnName, value, Operator.GT);
    }

    /**
     * Creates a 'greater than' conditional expression for a FLOAT value.
     *
     * @param value a FLOAT value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isGreaterThanFloat(float value) { // 创建单精度浮点型大于的条件表达式
      return new ConditionalExpression(columnName, value, Operator.GT);
    }

    /**
     * Creates a 'greater than' conditional expression for a DOUBLE value.
     *
     * @param value a DOUBLE value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isGreaterThanDouble(double value) { // 创建双精度浮点型大于的条件表达式
      return new ConditionalExpression(columnName, value, Operator.GT);
    }

    /**
     * Creates a 'greater than' conditional expression for a TEXT value.
     *
     * @param value a TEXT value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isGreaterThanText(String value) { // 创建文本类型大于的条件表达式（基于字典序）
      return new ConditionalExpression(columnName, value, Operator.GT);
    }

    /**
     * Creates a 'greater than' conditional expression for a BLOB value.
     *
     * @param value a BLOB value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isGreaterThanBlob(byte[] value) { // 创建二进制大对象（字节数组）大于的条件表达式（基于字节序）
      return new ConditionalExpression(columnName, value, Operator.GT);
    }

    /**
     * Creates a 'greater than' conditional expression for a BLOB value.
     *
     * @param value a BLOB value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isGreaterThanBlob(ByteBuffer value) { // 创建二进制大对象（ByteBuffer）大于的条件表达式（基于字节序）
      return new ConditionalExpression(columnName, value, Operator.GT);
    }

    /**
     * Creates a 'greater than' conditional expression for a DATE value.
     *
     * @param value a DATE value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isGreaterThanDate(LocalDate value) { // 创建日期类型大于的条件表达式
      return new ConditionalExpression(DateColumn.of(columnName, value), Operator.GT);
    }

    /**
     * Creates a 'greater than' conditional expression for a TIME value.
     *
     * @param value a TIME value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isGreaterThanTime(LocalTime value) { // 创建时间类型大于的条件表达式
      return new ConditionalExpression(TimeColumn.of(columnName, value), Operator.GT);
    }

    /**
     * Creates a 'greater than' conditional expression for a TIMESTAMP value.
     *
     * @param value a TIMESTAMP value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isGreaterThanTimestamp(LocalDateTime value) { // 创建时间戳类型（本地日期时间）大于的条件表达式
      return new ConditionalExpression(TimestampColumn.of(columnName, value), Operator.GT);
    }

    /**
     * Creates a 'greater than' conditional expression for a TIMESTAMPTZ value.
     *
     * @param value a TIMESTAMPTZ value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isGreaterThanTimestampTZ(Instant value) { // 创建带时区的时间戳类型大于的条件表达式
      return new ConditionalExpression(TimestampTZColumn.of(columnName, value), Operator.GT);
    }

    /**
     * Creates a 'greater than or equal' conditional expression for a BOOLEAN value.
     *
     * @param value a BOOLEAN value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isGreaterThanOrEqualToBoolean(boolean value) { // 创建布尔类型大于等于的条件表达式
      return new ConditionalExpression(columnName, value, Operator.GTE);
    }

    /**
     * Creates a 'greater than or equal' conditional expression for an INT value.
     *
     * @param value an INT value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isGreaterThanOrEqualToInt(int value) { // 创建整数类型大于等于的条件表达式
      return new ConditionalExpression(columnName, value, Operator.GTE);
    }

    /**
     * Creates a 'greater than or equal' conditional expression for a BIGINT value.
     *
     * @param value a BIGINT value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isGreaterThanOrEqualToBigInt(long value) { // 创建长整型大于等于的条件表达式
      return new ConditionalExpression(columnName, value, Operator.GTE);
    }

    /**
     * Creates a 'greater than or equal' conditional expression for a FLOAT value.
     *
     * @param value a FLOAT value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isGreaterThanOrEqualToFloat(float value) { // 创建单精度浮点型大于等于的条件表达式
      return new ConditionalExpression(columnName, value, Operator.GTE);
    }

    /**
     * Creates a 'greater than or equal' conditional expression for a DOUBLE value.
     *
     * @param value a DOUBLE value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isGreaterThanOrEqualToDouble(double value) { // 创建双精度浮点型大于等于的条件表达式
      return new ConditionalExpression(columnName, value, Operator.GTE);
    }

    /**
     * Creates a 'greater than or equal' conditional expression for a TEXT value.
     *
     * @param value a TEXT value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isGreaterThanOrEqualToText(String value) { // 创建文本类型大于等于的条件表达式（基于字典序）
      return new ConditionalExpression(columnName, value, Operator.GTE);
    }

    /**
     * Creates a 'greater than or equal' conditional expression for a BLOB value.
     *
     * @param value a BLOB value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isGreaterThanOrEqualToBlob(byte[] value) { // 创建二进制大对象（字节数组）大于等于的条件表达式（基于字节序）
      return new ConditionalExpression(columnName, value, Operator.GTE);
    }

    /**
     * Creates a 'greater than or equal' conditional expression for a BLOB value.
     *
     * @param value a BLOB value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isGreaterThanOrEqualToBlob(ByteBuffer value) { // 创建二进制大对象（ByteBuffer）大于等于的条件表达式（基于字节序）
      return new ConditionalExpression(columnName, value, Operator.GTE);
    }

    /**
     * Creates a 'greater than or equal' conditional expression for a DATE value.
     *
     * @param value a DATE value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isGreaterThanOrEqualToDate(LocalDate value) { // 创建日期类型大于等于的条件表达式
      return new ConditionalExpression(DateColumn.of(columnName, value), Operator.GTE);
    }

    /**
     * Creates a 'greater than or equal' conditional expression for a TIME value.
     *
     * @param value a TIME value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isGreaterThanOrEqualToTime(LocalTime value) { // 创建时间类型大于等于的条件表达式
      return new ConditionalExpression(TimeColumn.of(columnName, value), Operator.GTE);
    }

    /**
     * Creates a 'greater than or equal' conditional expression for a TIMESTAMP value.
     *
     * @param value a TIMESTAMP value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isGreaterThanOrEqualToTimestamp(LocalDateTime value) { // 创建时间戳类型（本地日期时间）大于等于的条件表达式
      return new ConditionalExpression(TimestampColumn.of(columnName, value), Operator.GTE);
    }

    /**
     * Creates a 'greater than or equal' conditional expression for a TIMESTAMPTZ value.
     *
     * @param value a TIMESTAMPTZ value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isGreaterThanOrEqualToTimestampTZ(Instant value) { // 创建带时区的时间戳类型大于等于的条件表达式
      return new ConditionalExpression(TimestampTZColumn.of(columnName, value), Operator.GTE);
    }

    /**
     * Creates a 'less than' conditional expression for a BOOLEAN value.
     *
     * @param value a BOOLEAN value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isLessThanBoolean(boolean value) { // 创建布尔类型小于的条件表达式
      return new ConditionalExpression(columnName, value, Operator.LT);
    }

    /**
     * Creates a 'less than' conditional expression for an INT value.
     *
     * @param value an INT value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isLessThanInt(int value) { // 创建整数类型小于的条件表达式
      return new ConditionalExpression(columnName, value, Operator.LT);
    }

    /**
     * Creates a 'less than' conditional expression for a BIGINT value.
     *
     * @param value a BIGINT value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isLessThanBigInt(long value) { // 创建长整型小于的条件表达式
      return new ConditionalExpression(columnName, value, Operator.LT);
    }

    /**
     * Creates a 'less than' conditional expression for a FLOAT value.
     *
     * @param value a FLOAT value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isLessThanFloat(float value) { // 创建单精度浮点型小于的条件表达式
      return new ConditionalExpression(columnName, value, Operator.LT);
    }

    /**
     * Creates a 'less than' conditional expression for a DOUBLE value.
     *
     * @param value a DOUBLE value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isLessThanDouble(double value) { // 创建双精度浮点型小于的条件表达式
      return new ConditionalExpression(columnName, value, Operator.LT);
    }

    /**
     * Creates a 'less than' conditional expression for a TEXT value.
     *
     * @param value a TEXT value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isLessThanText(String value) { // 创建文本类型小于的条件表达式（基于字典序）
      return new ConditionalExpression(columnName, value, Operator.LT);
    }

    /**
     * Creates a 'less than' conditional expression for a BLOB value.
     *
     * @param value a BLOB value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isLessThanBlob(byte[] value) { // 创建二进制大对象（字节数组）小于的条件表达式（基于字节序）
      return new ConditionalExpression(columnName, value, Operator.LT);
    }

    /**
     * Creates a 'less than' conditional expression for a BLOB value.
     *
     * @param value a BLOB value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isLessThanBlob(ByteBuffer value) { // 创建二进制大对象（ByteBuffer）小于的条件表达式（基于字节序）
      return new ConditionalExpression(columnName, value, Operator.LT);
    }

    /**
     * Creates a 'less than' conditional expression for a DATE value.
     *
     * @param value a DATE value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isLessThanDate(LocalDate value) { // 创建日期类型小于的条件表达式
      return new ConditionalExpression(DateColumn.of(columnName, value), Operator.LT);
    }

    /**
     * Creates a 'less than' conditional expression for a TIME value.
     *
     * @param value a TIME value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isLessThanTime(LocalTime value) { // 创建时间类型小于的条件表达式
      return new ConditionalExpression(TimeColumn.of(columnName, value), Operator.LT);
    }

    /**
     * Creates a 'less than' conditional expression for a TIMESTAMP value.
     *
     * @param value a TIMESTAMP value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isLessThanTimestamp(LocalDateTime value) { // 创建时间戳类型（本地日期时间）小于的条件表达式
      return new ConditionalExpression(TimestampColumn.of(columnName, value), Operator.LT);
    }

    /**
     * Creates a 'less than' conditional expression for a TIMESTAMPTZ value.
     *
     * @param value a TIMESTAMPTZ value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isLessThanTimestampTZ(Instant value) { // 创建带时区的时间戳类型小于的条件表达式
      return new ConditionalExpression(TimestampTZColumn.of(columnName, value), Operator.LT);
    }

    /**
     * Creates a 'less than or equal' conditional expression for a BOOLEAN value.
     *
     * @param value a BOOLEAN value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isLessThanOrEqualToBoolean(boolean value) { // 创建布尔类型小于等于的条件表达式
      return new ConditionalExpression(columnName, value, Operator.LTE);
    }

    /**
     * Creates a 'less than or equal' conditional expression for an INT value.
     *
     * @param value an INT value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isLessThanOrEqualToInt(int value) { // 创建整数类型小于等于的条件表达式
      return new ConditionalExpression(columnName, value, Operator.LTE);
    }

    /**
     * Creates a 'less than or equal' conditional expression for a BIGINT value.
     *
     * @param value a BIGINT value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isLessThanOrEqualToBigInt(long value) { // 创建长整型小于等于的条件表达式
      return new ConditionalExpression(columnName, value, Operator.LTE);
    }

    /**
     * Creates a 'less than or equal' conditional expression for a FLOAT value.
     *
     * @param value a FLOAT value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isLessThanOrEqualToFloat(float value) { // 创建单精度浮点型小于等于的条件表达式
      return new ConditionalExpression(columnName, value, Operator.LTE);
    }

    /**
     * Creates a 'less than or equal' conditional expression for a DOUBLE value.
     *
     * @param value a DOUBLE value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isLessThanOrEqualToDouble(double value) { // 创建双精度浮点型小于等于的条件表达式
      return new ConditionalExpression(columnName, value, Operator.LTE);
    }

    /**
     * Creates a 'less than or equal' conditional expression for a TEXT value.
     *
     * @param value a TEXT value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isLessThanOrEqualToText(String value) { // 创建文本类型小于等于的条件表达式（基于字典序）
      return new ConditionalExpression(columnName, value, Operator.LTE);
    }

    /**
     * Creates a 'less than or equal' conditional expression for a BLOB value.
     *
     * @param value a BLOB value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isLessThanOrEqualToBlob(byte[] value) { // 创建二进制大对象（字节数组）小于等于的条件表达式（基于字节序）
      return new ConditionalExpression(columnName, value, Operator.LTE);
    }

    /**
     * Creates a 'less than or equal' conditional expression for a BLOB value.
     *
     * @param value a BLOB value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isLessThanOrEqualToBlob(ByteBuffer value) { // 创建二进制大对象（ByteBuffer）小于等于的条件表达式（基于字节序）
      return new ConditionalExpression(columnName, value, Operator.LTE);
    }

    /**
     * Creates a 'less than or equal' conditional expression for a DATE value.
     *
     * @param value a DATE value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isLessThanOrEqualToDate(LocalDate value) { // 创建日期类型小于等于的条件表达式
      return new ConditionalExpression(DateColumn.of(columnName, value), Operator.LTE);
    }

    /**
     * Creates a 'less than or equal' conditional expression for a TIME value.
     *
     * @param value a TIME value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isLessThanOrEqualToTime(LocalTime value) { // 创建时间类型小于等于的条件表达式
      return new ConditionalExpression(TimeColumn.of(columnName, value), Operator.LTE);
    }

    /**
     * Creates a 'less than or equal' conditional expression for a TIMESTAMP value.
     *
     * @param value a TIMESTAMP value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isLessThanOrEqualToTimestamp(LocalDateTime value) { // 创建时间戳类型（本地日期时间）小于等于的条件表达式
      return new ConditionalExpression(TimestampColumn.of(columnName, value), Operator.LTE);
    }

    /**
     * Creates a 'less than or equal' conditional expression for a TIMESTAMPTZ value.
     *
     * @param value a TIMESTAMPTZ value used to compare with the target column
     * @return a conditional expression
     */
    public ConditionalExpression isLessThanOrEqualToTimestampTZ(Instant value) { // 创建带时区的时间戳类型小于等于的条件表达式
      return new ConditionalExpression(TimestampTZColumn.of(columnName, value), Operator.LTE);
    }

    /**
     * Creates a 'is null' conditional expression for a BOOLEAN value.
     *
     * @return a conditional expression
     */
    public ConditionalExpression isNullBoolean() { // 创建布尔类型为空的条件表达式
      return new ConditionalExpression(BooleanColumn.ofNull(columnName), Operator.IS_NULL);
    }

    /**
     * Creates a 'is null' conditional expression for an INT value.
     *
     * @return a conditional expression
     */
    public ConditionalExpression isNullInt() { // 创建整数类型为空的条件表达式
      return new ConditionalExpression(IntColumn.ofNull(columnName), Operator.IS_NULL);
    }

    /**
     * Creates a 'is null' conditional expression for a BIGINT value.
     *
     * @return a conditional expression
     */
    public ConditionalExpression isNullBigInt() { // 创建长整型为空的条件表达式
      return new ConditionalExpression(BigIntColumn.ofNull(columnName), Operator.IS_NULL);
    }

    /**
     * Creates a 'is null' conditional expression for a FLOAT value.
     *
     * @return a conditional expression
     */
    public ConditionalExpression isNullFloat() { // 创建单精度浮点型为空的条件表达式
      return new ConditionalExpression(FloatColumn.ofNull(columnName), Operator.IS_NULL);
    }

    /**
     * Creates a 'is null' conditional expression for a DOUBLE value.
     *
     * @return a conditional expression
     */
    public ConditionalExpression isNullDouble() { // 创建双精度浮点型为空的条件表达式
      return new ConditionalExpression(DoubleColumn.ofNull(columnName), Operator.IS_NULL);
    }

    /**
     * Creates a 'is null' conditional expression for a TEXT value.
     *
     * @return a conditional expression
     */
    public ConditionalExpression isNullText() { // 创建文本类型为空的条件表达式
      return new ConditionalExpression(TextColumn.ofNull(columnName), Operator.IS_NULL);
    }

    /**
     * Creates a 'is null' conditional expression for a BLOB value.
     *
     * @return a conditional expression
     */
    public ConditionalExpression isNullBlob() { // 创建二进制大对象为空的条件表达式
      return new ConditionalExpression(BlobColumn.ofNull(columnName), Operator.IS_NULL);
    }

    /**
     * Creates an 'is null' conditional expression for a DATE value.
     *
     * @return a conditional expression
     */
    public ConditionalExpression isNullDate() { // 创建日期类型为空的条件表达式
      return new ConditionalExpression(DateColumn.ofNull(columnName), Operator.IS_NULL);
    }

    /**
     * Creates an 'is null' conditional expression for a TIME value.
     *
     * @return a conditional expression
     */
    public ConditionalExpression isNullTime() { // 创建时间类型为空的条件表达式
      return new ConditionalExpression(TimeColumn.ofNull(columnName), Operator.IS_NULL);
    }

    /**
     * Creates an 'is null' conditional expression for a TIMESTAMP value.
     *
     * @return a conditional expression
     */
    public ConditionalExpression isNullTimestamp() { // 创建时间戳类型（本地日期时间）为空的条件表达式
      return new ConditionalExpression(TimestampColumn.ofNull(columnName), Operator.IS_NULL);
    }

    /**
     * Creates an 'is null' conditional expression for a TIMESTAMPTZ value.
     *
     * @return a conditional expression
     */
    public ConditionalExpression isNullTimestampTZ() { // 创建带时区的时间戳类型为空的条件表达式
      return new ConditionalExpression(TimestampTZColumn.ofNull(columnName), Operator.IS_NULL);
    }

    /**
     * Creates a 'is not null' conditional expression for a BOOLEAN value.
     *
     * @return a conditional expression
     */
    public ConditionalExpression isNotNullBoolean() { // 创建布尔类型不为空的条件表达式
      return new ConditionalExpression(BooleanColumn.ofNull(columnName), Operator.IS_NOT_NULL);
    }

    /**
     * Creates a 'is not null' conditional expression for an INT value.
     *
     * @return a conditional expression
     */
    public ConditionalExpression isNotNullInt() { // 创建整数类型不为空的条件表达式
      return new ConditionalExpression(IntColumn.ofNull(columnName), Operator.IS_NOT_NULL);
    }

    /**
     * Creates a 'is not null' conditional expression for a BIGINT value.
     *
     * @return a conditional expression
     */
    public ConditionalExpression isNotNullBigInt() { // 创建长整型不为空的条件表达式
      return new ConditionalExpression(BigIntColumn.ofNull(columnName), Operator.IS_NOT_NULL);
    }

    /**
     * Creates a 'is not null' conditional expression for a FLOAT value.
     *
     * @return a conditional expression
     */
    public ConditionalExpression isNotNullFloat() { // 创建单精度浮点型不为空的条件表达式
      return new ConditionalExpression(FloatColumn.ofNull(columnName), Operator.IS_NOT_NULL);
    }

    /**
     * Creates a 'is not null' conditional expression for a DOUBLE value.
     *
     * @return a conditional expression
     */
    public ConditionalExpression isNotNullDouble() { // 创建双精度浮点型不为空的条件表达式
      return new ConditionalExpression(DoubleColumn.ofNull(columnName), Operator.IS_NOT_NULL);
    }

    /**
     * Creates a 'is not null' conditional expression for a TEXT value.
     *
     * @return a conditional expression
     */
    public ConditionalExpression isNotNullText() { // 创建文本类型不为空的条件表达式
      return new ConditionalExpression(TextColumn.ofNull(columnName), Operator.IS_NOT_NULL);
    }

    /**
     * Creates a 'is not null' conditional expression for a BLOB value.
     *
     * @return a conditional expression
     */
    public ConditionalExpression isNotNullBlob() { // 创建二进制大对象不为空的条件表达式
      return new ConditionalExpression(BlobColumn.ofNull(columnName), Operator.IS_NOT_NULL);
    }

    /**
     * Creates an 'is not null' conditional expression for a DATE value.
     *
     * @return a conditional expression
     */
    public ConditionalExpression isNotNullDate() { // 创建日期类型不为空的条件表达式
      return new ConditionalExpression(DateColumn.ofNull(columnName), Operator.IS_NOT_NULL);
    }

    /**
     * Creates an 'is not null' conditional expression for a TIME value.
     *
     * @return a conditional expression
     */
    public ConditionalExpression isNotNullTime() { // 创建时间类型不为空的条件表达式
      return new ConditionalExpression(TimeColumn.ofNull(columnName), Operator.IS_NOT_NULL);
    }

    /**
     * Creates an 'is not null' conditional expression for a TIMESTAMP value.
     *
     * @return a conditional expression
     */
    public ConditionalExpression isNotNullTimestamp() { // 创建时间戳类型（本地日期时间）不为空的条件表达式
      return new ConditionalExpression(TimestampColumn.ofNull(columnName), Operator.IS_NOT_NULL);
    }

    /**
     * Creates an 'is not null' conditional expression for a TIMESTAMPTZ value.
     *
     * @return a conditional expression
     */
    public ConditionalExpression isNotNullTimestampTZ() { // 创建带时区的时间戳类型不为空的条件表达式
      return new ConditionalExpression(TimestampTZColumn.ofNull(columnName), Operator.IS_NOT_NULL);
    }

    /**
     * Creates a 'like' conditional expression for a TEXT value. For the escape character, the
     * default one ("\\", i.e., backslash) is used.
     *
     * @param value a TEXT value used to compare with the target column
     * @return a like conditional expression
     */
    public LikeExpression isLikeText(String value) { // 创建文本类型LIKE条件表达式，使用默认转义字符（反斜杠）
      return new LikeExpression(TextColumn.of(columnName, value), Operator.LIKE);
    }

    /**
     * Creates a 'like' conditional expression for a TEXT value with an escape character. The escape
     * character must be a string of a single character or an empty string. If an empty string is
     * specified, the escape character is disabled.
     *
     * @param value a pattern used to compare with the target column
     * @param escape an escape character used in the pattern
     * @return a like conditional expression
     */
    public LikeExpression isLikeText(String value, String escape) { // 创建文本类型LIKE条件表达式，支持自定义转义字符
      return new LikeExpression(TextColumn.of(columnName, value), Operator.LIKE, escape);
    }

    /**
     * Creates a 'not like' conditional expression for a TEXT value.
     *
     * @param value a TEXT value used to compare with the target column
     * @return a not-like conditional expression
     */
    public LikeExpression isNotLikeText(String value) { // 创建文本类型NOT LIKE条件表达式，使用默认转义字符（反斜杠）
      return new LikeExpression(TextColumn.of(columnName, value), Operator.NOT_LIKE);
    }

    /**
     * Creates a 'not like' conditional expression for a TEXT value with escape a character.
     *
     * @param value a pattern used to compare with the target column
     * @param escape an escape character used in the pattern
     * @return a not-like like conditional expression
     */
    public LikeExpression isNotLikeText(String value, String escape) { // 创建文本类型NOT LIKE条件表达式，支持自定义转义字符
      return new LikeExpression(TextColumn.of(columnName, value), Operator.NOT_LIKE, escape);
    }
  }

  public static class PutIfBuilder { // PutIf条件构建器内部类，用于链式构建多个条件表达式并最终生成PutIf条件

    private final List<ConditionalExpression> conditionalExpressions; // 条件表达式列表，存储所有通过and()方法添加的条件

    private PutIfBuilder(ConditionalExpression conditionalExpression) { // 构造函数，初始化条件表达式列表并添加第一个条件
      check(conditionalExpression); // 检查条件表达式是否合法（不允许LIKE和NOT_LIKE操作符）
      conditionalExpressions = new ArrayList<>(); // 创建空的ArrayList来存储条件表达式
      conditionalExpressions.add(conditionalExpression); // 将第一个条件表达式添加到列表中
    }

    /**
     * Adds a condition for a PutIf condition.
     *
     * @param conditionalExpression a condition for a PutIf condition
     * @return a builder object
     */
    public PutIfBuilder and(ConditionalExpression conditionalExpression) { // 添加另一个条件表达式到PutIf条件中，支持链式调用
      check(conditionalExpression); // 检查条件表达式是否合法（不允许LIKE和NOT_LIKE操作符）
      conditionalExpressions.add(conditionalExpression); // 将新的条件表达式添加到列表中
      return this; // 返回当前构建器实例，支持链式调用
    }

    /**
     * Builds a PutIf condition with the specified conditional expressions.
     *
     * @return a PutIf condition
     */
    public PutIf build() { // 构建最终的PutIf条件对象，包含所有添加的条件表达式
      return new PutIf(conditionalExpressions); // 使用条件表达式列表创建PutIf对象
    }

    private void check(ConditionalExpression conditionalExpression) { // 私有方法：检查条件表达式是否允许用于PutIf
      if (conditionalExpression.getOperator().equals(Operator.LIKE) // 判断操作符是否为LIKE
          || conditionalExpression.getOperator().equals(Operator.NOT_LIKE)) { // 或NOT_LIKE
        throw new IllegalArgumentException( // 如果是LIKE或NOT_LIKE，抛出非法参数异常
            CoreError.CONDITION_BUILD_ERROR_CONDITION_NOT_ALLOWED_FOR_PUT_IF.buildMessage( // 构建错误消息
                conditionalExpression)); // 传入条件表达式以提供详细的错误信息
      }
    }
  }

  public static class DeleteIfBuilder { // DeleteIf条件构建器内部类，用于链式构建多个条件表达式并最终生成DeleteIf条件

    private final List<ConditionalExpression> conditionalExpressions; // 条件表达式列表，存储所有通过and()方法添加的条件

    private DeleteIfBuilder(ConditionalExpression conditionalExpression) { // 构造函数，初始化条件表达式列表并添加第一个条件
      check(conditionalExpression); // 检查条件表达式是否合法（不允许LIKE和NOT_LIKE操作符）
      conditionalExpressions = new ArrayList<>(); // 创建空的ArrayList来存储条件表达式
      conditionalExpressions.add(conditionalExpression); // 将第一个条件表达式添加到列表中
    }

    /**
     * Adds a condition for a DeleteIf condition.
     *
     * @param conditionalExpression a condition for a DeleteIf condition
     * @return a builder object
     */
    public DeleteIfBuilder and(ConditionalExpression conditionalExpression) { // 添加另一个条件表达式到DeleteIf条件中，支持链式调用
      check(conditionalExpression); // 检查条件表达式是否合法（不允许LIKE和NOT_LIKE操作符）
      conditionalExpressions.add(conditionalExpression); // 将新的条件表达式添加到列表中
      return this; // 返回当前构建器实例，支持链式调用
    }

    /**
     * Builds a DeleteIf condition with the specified conditional expressions.
     *
     * @return a DeleteIf condition
     */
    public DeleteIf build() { // 构建最终的DeleteIf条件对象，包含所有添加的条件表达式
      return new DeleteIf(conditionalExpressions); // 使用条件表达式列表创建DeleteIf对象
    }

    private void check(ConditionalExpression conditionalExpression) { // 私有方法：检查条件表达式是否允许用于DeleteIf
      if (conditionalExpression.getOperator().equals(Operator.LIKE) // 判断操作符是否为LIKE
          || conditionalExpression.getOperator().equals(Operator.NOT_LIKE)) { // 或NOT_LIKE
        throw new IllegalArgumentException( // 如果是LIKE或NOT_LIKE，抛出非法参数异常
            CoreError.CONDITION_BUILD_ERROR_CONDITION_NOT_ALLOWED_FOR_DELETE_IF.buildMessage( // 构建错误消息
                conditionalExpression)); // 传入条件表达式以提供详细的错误信息
      }
    }
  }

  public static class UpdateIfBuilder { // UpdateIf条件构建器内部类，用于链式构建多个条件表达式并最终生成UpdateIf条件

    private final List<ConditionalExpression> conditionalExpressions; // 条件表达式列表，存储所有通过and()方法添加的条件

    private UpdateIfBuilder(ConditionalExpression conditionalExpression) { // 构造函数，初始化条件表达式列表并添加第一个条件
      check(conditionalExpression); // 检查条件表达式是否合法（不允许LIKE和NOT_LIKE操作符）
      conditionalExpressions = new ArrayList<>(); // 创建空的ArrayList来存储条件表达式
      conditionalExpressions.add(conditionalExpression); // 将第一个条件表达式添加到列表中
    }

    /**
     * Adds a condition for an UpdateIf condition.
     *
     * @param conditionalExpression a condition for an UpdateIf condition
     * @return a builder object
     */
    public UpdateIfBuilder and(ConditionalExpression conditionalExpression) { // 添加另一个条件表达式到UpdateIf条件中，支持链式调用
      check(conditionalExpression); // 检查条件表达式是否合法（不允许LIKE和NOT_LIKE操作符）
      conditionalExpressions.add(conditionalExpression); // 将新的条件表达式添加到列表中
      return this; // 返回当前构建器实例，支持链式调用
    }

    /**
     * Builds an UpdateIf condition with the specified conditional expressions.
     *
     * @return an UpdateIf condition
     */
    public UpdateIf build() { // 构建最终的UpdateIf条件对象，包含所有添加的条件表达式
      return new UpdateIf(conditionalExpressions); // 使用条件表达式列表创建UpdateIf对象
    }

    private void check(ConditionalExpression conditionalExpression) { // 私有方法：检查条件表达式是否允许用于UpdateIf
      if (conditionalExpression.getOperator().equals(Operator.LIKE) // 判断操作符是否为LIKE
          || conditionalExpression.getOperator().equals(Operator.NOT_LIKE)) { // 或NOT_LIKE
        throw new IllegalArgumentException( // 如果是LIKE或NOT_LIKE，抛出非法参数异常
            CoreError.CONDITION_BUILD_ERROR_CONDITION_NOT_ALLOWED_FOR_UPDATE_IF.buildMessage( // 构建错误消息
                conditionalExpression)); // 传入条件表达式以提供详细的错误信息
      }
    }
  }
}