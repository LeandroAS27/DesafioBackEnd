ALTER TABLE pagamento DROP CONSTRAINT ck_pagamento_gateway;

ALTER TABLE pagamento ADD CONSTRAINT ck_pagamento_gateway
    CHECK (gateway_utilizado IN ('juntossefaz', 'pagsmile', 'simulado'));
