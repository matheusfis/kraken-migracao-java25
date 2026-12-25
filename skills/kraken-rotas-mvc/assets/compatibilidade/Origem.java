package exemplo.compatibilidade;

/** De onde vem um parametro. No JAX-RS, valor invalido no endereco vale 404, e no resto do pedido vale 400. */
enum Origem {

    CAMINHO(404),
    CONSULTA(404),
    MATRIZ(404),
    CABECALHO(400),
    COOKIE(400),
    FORMULARIO(400);

    private final int statusDaRecusa;

    Origem(int statusDaRecusa) {
        this.statusDaRecusa = statusDaRecusa;
    }

    /** So no caminho o ultimo valor repetido ganha. */
    boolean valeOUltimo() {
        return this == CAMINHO;
    }

    RespostaPronta recusarNumero(Throwable causa) {
        String classe = statusDaRecusa == 404 ? "NotFoundException" : "BadRequestException";
        return RespostaPronta.recusa(statusDaRecusa, classe, null, causa);
    }

    RespostaPronta recusar(String classe, Throwable causa) {
        return RespostaPronta.recusa(statusDaRecusa, classe, null, causa);
    }
}
