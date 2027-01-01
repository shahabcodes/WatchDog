//! What Okiddo Kids decides and how it seals data. Nothing here touches Windows or the
//! network, so every rule can be tested on its own. The phones' code is the reference:
//! `core/model`, `core/common/crypto` and `child-app/.../enforcement`.

pub mod closing;
pub mod codec;
pub mod crypto;
pub mod decide;
pub mod focus;
pub mod grants;
pub mod keyshare;
pub mod locks;
pub mod moment;
pub mod rules;
pub mod sites;
pub mod tally;
