package exemplo.compatibilidade;

import org.apache.cxf.jaxrs.lifecycle.ResourceProvider;
import org.apache.cxf.message.Message;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;

/** A1: cria um objeto da classe de rota a cada chamada, como o JAX-RS manda, com as dependências do Spring. */
class PorChamada implements ResourceProvider {
    private final AutowireCapableBeanFactory spring;
    private final Class<?> tipo;

    PorChamada(AutowireCapableBeanFactory spring, Class<?> tipo) {
        this.spring = spring;
        this.tipo = tipo;
    }

    @Override
    public Object getInstance(Message chamada) {
        return spring.createBean(tipo);
    }

    @Override
    public void releaseInstance(Message chamada, Object rota) {
        spring.destroyBean(rota);
    }

    @Override
    public Class<?> getResourceClass() {
        return tipo;
    }

    @Override
    public boolean isSingleton() {
        return false;
    }
}
