# Do Jackson 1 ou 2 para o Jackson 3

As anotações comuns continuam em `com.fasterxml.jackson.annotation`. Todo o resto mudou de `com.fasterxml.jackson` para `tools.jackson`.

## Configuração do `ObjectMapper`

O `JsonMapper` não pode mais ser alterado depois de criado. A configuração vai em um ajuste, sem `@Order`, para rodar depois do ajuste da camada:

```java
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import tools.jackson.databind.DeserializationFeature;

@Configuration(proxyBeanMethods = false)
class JsonDoServico {
    @Bean
    JsonMapperBuilderCustomizer opcoesDoServicoAntigo() {
        return json -> json
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)   // o antigo desligava
                .defaultDateFormat(new SimpleDateFormat("dd/MM/yyyy", Locale.ROOT));
    }
}
```

| Antes | Agora |
|---|---|
| `mapper.setSerializationInclusion(NON_NULL)` | `json.changeDefaultPropertyInclusion(i -> i.withValueInclusion(NON_NULL))` |
| `mapper.setDateFormat(f)` | `json.defaultDateFormat(f)` |
| `mapper.setTimeZone(z)` | `json.defaultTimeZone(z)` |
| `mapper.setPropertyNamingStrategy(...)` | `json.propertyNamingStrategy(...)` |
| `mapper.registerModule(new JavaTimeModule())` | `compatibilidade.modulo-de-datas=true`. Sem isso, a camada escreve o objeto que saía sem o módulo |
| `mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)` | `json.disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)` |
| O mesmo, com Jackson 2.9 ou mais antigo e um campo `Duration` | Acrescente `json.disable(DateTimeFeature.WRITE_DURATIONS_AS_TIMESTAMPS)`. Até a 2.9 saía `"PT1M30.5S"`, e da 2.10 em diante, `90.500000000` |
| O mesmo, e a data termina em `+0000` ou em `+00:00` | Nada a acrescentar. Com `compatibilidade.json` na versão certa, a camada escreve `+0000` até a 2.10 e `+00:00` da 2.11 em diante |
| `mapper.registerModule(new JaxbAnnotationModule())` ou `JacksonJaxbJsonProvider` | `json.annotationIntrospector(AnnotationIntrospector.pair(new JacksonAnnotationIntrospector(), new JakartaXmlBindAnnotationIntrospector()))` |
| `mapper.addMixIn(A, B)` | `json.addMixIn(A, B)` |

## Serializador próprio

| Antes | Agora |
|---|---|
| `com.fasterxml.jackson.databind.ser.std.StdSerializer` | `tools.jackson.databind.ser.std.StdSerializer` |
| `JsonSerializer<T>`, `JsonDeserializer<T>` | `ValueSerializer<T>`, `ValueDeserializer<T>` |
| `serialize(T, JsonGenerator, SerializerProvider) throws IOException` | `serialize(T, JsonGenerator, SerializationContext)`, sem `throws` |
| `gen.writeFieldName("x")` | `gen.writeName("x")` |
| `gen.writeStringField("x", v)` | `gen.writeStringProperty("x", v)` |
| `gen.writeNumberField("x", v)` | `gen.writeNumberProperty("x", v)` |
| `gen.writeObject(v)`, `gen.writeObjectField("x", v)` | `gen.writePOJO(v)`, `gen.writePOJOProperty("x", v)` |
| `Module`, `SimpleModule` | `JacksonModule`, `SimpleModule` em `tools.jackson.databind.module` |

O tratamento de erro também muda: `JsonProcessingException` e `IOException` viram `JacksonException`, que não obriga `catch`. Um `catch (IOException e)` antigo deixa de pegar erro de JSON e o status pode mudar.
