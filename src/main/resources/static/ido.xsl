<?xml version="1.0" encoding="UTF-8"?>
<xsl:stylesheet version="1.0" xmlns:xsl="http://www.w3.org/1999/XSL/Transform">
  <xsl:output method="html" encoding="UTF-8" indent="yes"/>
  <xsl:param name="format" select="'xml'"/>

  <xsl:variable name="resource"><xsl:apply-templates select="/*" mode="path"/></xsl:variable>
  <xsl:variable name="title">
    <xsl:choose>
      <xsl:when test="$resource = 'programs'">Программы</xsl:when>
      <xsl:when test="$resource = 'groups'">Группы</xsl:when>
      <xsl:when test="$resource = 'students'">Слушатели</xsl:when>
      <xsl:when test="$resource = 'enrollments'">Записи на обучение</xsl:when>
      <xsl:when test="$resource = 'contracts'">Договоры</xsl:when>
      <xsl:when test="$resource = 'orders'">Приказы</xsl:when>
      <xsl:when test="$resource = 'order-items'">Строки приказов</xsl:when>
      <xsl:when test="$resource = 'documents'">Документы</xsl:when>
      <xsl:otherwise>Ошибка запроса</xsl:otherwise>
    </xsl:choose>
  </xsl:variable>

  <xsl:template match="collection" mode="path"><xsl:value-of select="resource"/></xsl:template>
  <xsl:template match="error" mode="path"/>
  <xsl:template match="Program|program" mode="path">programs</xsl:template>
  <xsl:template match="StudyGroup|group" mode="path">groups</xsl:template>
  <xsl:template match="Student|student" mode="path">students</xsl:template>
  <xsl:template match="Enrollment|enrollment" mode="path">enrollments</xsl:template>
  <xsl:template match="Contract|contract" mode="path">contracts</xsl:template>
  <xsl:template match="EducationOrder|order" mode="path">orders</xsl:template>
  <xsl:template match="OrderItem|orderItem" mode="path">order-items</xsl:template>
  <xsl:template match="EducationDocument|document" mode="path">documents</xsl:template>

  <xsl:template match="/">
    <html lang="ru">
      <head>
        <meta charset="utf-8"/>
        <meta name="viewport" content="width=device-width, initial-scale=1"/>
        <title><xsl:value-of select="$title"/> · ИДО</title>
        <link rel="stylesheet" href="/admin.css"/>
        <link rel="stylesheet" href="/rest.css"/>
      </head>
      <body>
        <aside>
          <a class="brand" href="/">ИДО</a>
          <nav aria-label="Ресурсы">
            <small>REST API</small>
            <a href="/api/programs?format={$format}">Программы</a>
            <a href="/api/groups?format={$format}">Группы</a>
            <a href="/api/students?format={$format}">Слушатели</a>
            <a href="/api/enrollments?format={$format}">Записи на обучение</a>
            <a href="/api/contracts?format={$format}">Договоры</a>
            <a href="/api/orders?format={$format}">Приказы</a>
            <a href="/api/order-items?format={$format}">Строки приказов</a>
            <a href="/api/documents?format={$format}">Документы</a>
          </nav>
          <small><a href="/">Перейти к управлению →</a></small>
        </aside>
        <main>
          <div class="top">
            <h1>
              <xsl:value-of select="$title"/>
              <xsl:if test="/*/id"> · № <xsl:value-of select="/*/id"/></xsl:if>
            </h1>
            <xsl:if test="not(error)">
              <nav class="formats" aria-label="Формат ответа">
                <a href="?format=html">HTML</a>
                <a href="?format=xml">XML</a>
                <a href="?format=json">JSON</a>
              </nav>
            </xsl:if>
          </div>
          <xsl:choose>
            <xsl:when test="error">
              <section><h2><xsl:value-of select="error/status"/> · <xsl:value-of select="error/message"/></h2></section>
            </xsl:when>
            <xsl:when test="collection">
              <p>Записей в разделе — <xsl:value-of select="count(collection/item)"/></p>
              <section>
                <xsl:choose>
                  <xsl:when test="collection/item">
                    <table>
                      <thead><tr>
                        <xsl:for-each select="collection/item[1]/*">
                          <th scope="col"><xsl:apply-templates select="." mode="label"/></th>
                        </xsl:for-each>
                      </tr></thead>
                      <tbody>
                        <xsl:for-each select="collection/item">
                          <tr>
                            <xsl:for-each select="*">
                              <td><xsl:apply-templates select="." mode="value"/></td>
                            </xsl:for-each>
                          </tr>
                        </xsl:for-each>
                      </tbody>
                    </table>
                  </xsl:when>
                  <xsl:otherwise><h2>Записей пока нет</h2></xsl:otherwise>
                </xsl:choose>
              </section>
            </xsl:when>
            <xsl:otherwise>
              <p><a href="/api/{$resource}?format={$format}">← К списку</a></p>
              <section class="record">
                <table><tbody>
                  <xsl:for-each select="/*/*">
                    <tr>
                      <th scope="row"><xsl:apply-templates select="." mode="label"/></th>
                      <td><xsl:apply-templates select="." mode="value"/></td>
                    </tr>
                  </xsl:for-each>
                </tbody></table>
              </section>
            </xsl:otherwise>
          </xsl:choose>
        </main>
      </body>
    </html>
  </xsl:template>

  <xsl:template match="item/id" mode="value">
    <a href="/api/{$resource}/{.}?format={$format}">№ <xsl:value-of select="."/></a>
  </xsl:template>

  <xsl:template match="*[id]" mode="value">
    <xsl:variable name="path"><xsl:apply-templates select="." mode="path"/></xsl:variable>
    <a href="/api/{$path}/{id}?format={$format}">
      <xsl:choose>
        <xsl:when test="title|code|fullName|number"><xsl:value-of select="title|code|fullName|number"/></xsl:when>
        <xsl:when test="student">№ <xsl:value-of select="id"/> · <xsl:value-of select="student/fullName"/></xsl:when>
        <xsl:otherwise>№ <xsl:value-of select="id"/> · <xsl:value-of select="enrollment/student/fullName"/></xsl:otherwise>
      </xsl:choose>
    </a>
  </xsl:template>

  <xsl:template match="*" mode="value">
    <xsl:choose>
      <xsl:when test="not(normalize-space(.))">—</xsl:when>
      <xsl:when test="self::posted and . = 'true'">Да</xsl:when>
      <xsl:when test="self::posted">Нет</xsl:when>
      <xsl:otherwise><xsl:value-of select="."/></xsl:otherwise>
    </xsl:choose>
  </xsl:template>

  <xsl:template match="kind|status" mode="value">
    <xsl:choose>
      <xsl:when test=". = 'ADVANCED'">Повышение квалификации</xsl:when>
      <xsl:when test=". = 'RETRAINING'">Профессиональная переподготовка</xsl:when>
      <xsl:when test=". = 'GENERAL'">Общеразвивающая программа</xsl:when>
      <xsl:when test=". = 'ADMIT'">Зачисление</xsl:when>
      <xsl:when test=". = 'EXPEL'">Отчисление</xsl:when>
      <xsl:when test=". = 'LEAVE'">Академический отпуск</xsl:when>
      <xsl:when test=". = 'RETURN'">Выход из отпуска</xsl:when>
      <xsl:when test=". = 'ISSUE'">Выдача документа</xsl:when>
      <xsl:when test=". = 'ACTIVE'">Обучается</xsl:when>
      <xsl:when test=". = 'PENDING'">Ожидает зачисления</xsl:when>
      <xsl:when test=". = 'EXPELLED'">Отчислен</xsl:when>
      <xsl:when test=". = 'ON_LEAVE'">В отпуске</xsl:when>
      <xsl:otherwise><xsl:value-of select="."/></xsl:otherwise>
    </xsl:choose>
  </xsl:template>

  <xsl:template match="id" mode="label">Код</xsl:template>
  <xsl:template match="title" mode="label">Название</xsl:template>
  <xsl:template match="kind" mode="label">Вид</xsl:template>
  <xsl:template match="hours" mode="label">Часы</xsl:template>
  <xsl:template match="price" mode="label">Стоимость, ₽</xsl:template>
  <xsl:template match="code" mode="label">Шифр группы</xsl:template>
  <xsl:template match="program" mode="label">Программа</xsl:template>
  <xsl:template match="startDate" mode="label">Начало занятий</xsl:template>
  <xsl:template match="endDate" mode="label">Окончание занятий</xsl:template>
  <xsl:template match="capacity" mode="label">Количество мест</xsl:template>
  <xsl:template match="fullName" mode="label">ФИО</xsl:template>
  <xsl:template match="birthDate" mode="label">Дата рождения</xsl:template>
  <xsl:template match="phone" mode="label">Телефон</xsl:template>
  <xsl:template match="email" mode="label">Электронная почта</xsl:template>
  <xsl:template match="student" mode="label">Слушатель</xsl:template>
  <xsl:template match="group" mode="label">Группа</xsl:template>
  <xsl:template match="enrolledOn" mode="label">Дата записи</xsl:template>
  <xsl:template match="status" mode="label">Статус</xsl:template>
  <xsl:template match="number" mode="label">Номер</xsl:template>
  <xsl:template match="signedOn" mode="label">Дата договора</xsl:template>
  <xsl:template match="enrollment" mode="label">Запись на обучение</xsl:template>
  <xsl:template match="payerName" mode="label">Плательщик</xsl:template>
  <xsl:template match="amount" mode="label">Сумма, ₽</xsl:template>
  <xsl:template match="issuedOn" mode="label">Дата выдачи</xsl:template>
  <xsl:template match="reason" mode="label">Основание</xsl:template>
  <xsl:template match="posted" mode="label">Проведён</xsl:template>
  <xsl:template match="order" mode="label">Приказ</xsl:template>
  <xsl:template match="leaveStart" mode="label">Начало отпуска</xsl:template>
  <xsl:template match="leaveEnd" mode="label">Конец отпуска</xsl:template>
  <xsl:template match="returnDate" mode="label">Дата выхода</xsl:template>
  <xsl:template match="orderItem" mode="label">Строка приказа</xsl:template>
  <xsl:template match="series" mode="label">Серия</xsl:template>
  <xsl:template match="registrationNumber" mode="label">Регистрационный номер</xsl:template>
  <xsl:template match="issuedOn[../posted]" mode="label">Дата приказа</xsl:template>
</xsl:stylesheet>
