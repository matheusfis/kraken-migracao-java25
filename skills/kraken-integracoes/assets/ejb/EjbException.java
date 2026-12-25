package exemplo.ejb;

/** A EJBException do servidor: o que saia de um EJB quando ele falhava com um RuntimeException. */
public class EjbException extends RuntimeException {

    public EjbException(Throwable causa) {
        super("See nested exception; nested exception is: " + causa, causa);
    }
}
