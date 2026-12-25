package exemplo.compatibilidade;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.apache.cxf.Bus;
import org.apache.cxf.endpoint.Server;
import org.apache.cxf.jaxrs.JAXRSServerFactoryBean;
import org.apache.cxf.jaxrs.lifecycle.ResourceProvider;
import org.apache.cxf.jaxrs.validation.JAXRSBeanValidationInvoker;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Publica as classes JAX-RS no Apache CXF com as regras do Liberty: um objeto por chamada e validação ligada. */
@Configuration(proxyBeanMethods = false)
public class ServidorJaxrs {

    /** TROCAR: as classes com @Path. Se o serviço antigo tinha mais de um @ApplicationPath, faça um servidor para cada um. */
    private static final List<Class<?>> ROTAS = List.of();

    /** TROCAR: os tratadores de erro, filtros, interceptadores e conversores que estavam registrados, com @Provider ou à mão. */
    private static final List<Class<?>> EXTENSOES = List.of();

    @Bean
    Server rotas(Bus bus, AutowireCapableBeanFactory spring) {
        JAXRSServerFactoryBean fabrica = new JAXRSServerFactoryBean();
        fabrica.setBus(bus);
        fabrica.setAddress("/");
        fabrica.setResourceProviders(ROTAS.stream().map(c -> (ResourceProvider) new PorChamada(spring, c)).toList());
        List<Object> extensoes = EXTENSOES.stream().map(spring::createBean).collect(Collectors.toList());
        extensoes.add(JsonComoAntes.provedor());
        fabrica.setProviders(extensoes);
        // A2: com um objeto por chamada, o interceptador de validação do CXF deixa tudo passar. Quem valida é o invoker.
        // Se o serviço antigo não ligava beanValidation no server.xml, apague esta linha (A8).
        fabrica.setInvoker(new JAXRSBeanValidationInvoker());
        // E12: o Liberty troca o método quando o pedido traz X-HTTP-Method-Override.
        fabrica.setProperties(Map.of("org.apache.cxf.jaxrs.allow.http.method.override", true));
        return fabrica.create();
    }
}
