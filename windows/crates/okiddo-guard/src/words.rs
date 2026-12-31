//! What setup says, in English or Arabic. It is a parent who reads this.

use windows::Win32::Globalization::GetUserDefaultUILanguage;
use windows::Win32::UI::WindowsAndMessaging::{
    IDOK, MB_ICONINFORMATION, MB_ICONWARNING, MB_OK, MB_OKCANCEL, MB_RIGHT, MB_RTLREADING, MB_SETFOREGROUND,
    MESSAGEBOX_STYLE, MessageBoxW,
};
use windows::core::{HSTRING, w};

const ARABIC: u16 = 0x01;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Say {
    /// Before setup, with the account's name.
    Ready,
    /// The same, for an account that can take Okiddo Kids off again.
    ReadyAdministrator,
    Installed,
    Older,
    Failed,
    TakeOff,
    TakenOff,
    /// A parent still looks after this PC.
    AskAParent,
    /// It can't be asked whether a parent does.
    NotRunning,
}

impl Say {
    fn english(self) -> &'static str {
        match self {
            Self::Ready => {
                "Okiddo Kids will look after this Windows account:\n\n{}\n\nIt starts with Windows. After a parent joins, only a parent can take it off."
            }
            Self::ReadyAdministrator => {
                "Okiddo Kids will look after this Windows account:\n\n{}\n\nThis account is an administrator, so whoever uses it can remove Okiddo Kids. For it to hold, make this a standard account in Windows Settings, and keep the administrator password to yourself."
            }
            Self::Installed => "Okiddo Kids is ready. Scan the code in its window with Okiddo on your phone.",
            Self::Older => "A newer version of Okiddo Kids is already on this computer.",
            Self::Failed => "That didn't work. Nothing is lost: try again.\n\n{}",
            Self::TakeOff => "Take Okiddo Kids off this computer?",
            Self::TakenOff => "Okiddo Kids is off this computer.",
            Self::AskAParent => {
                "A parent looks after this computer. First remove it in Okiddo on the parent's phone, then try again."
            }
            Self::NotRunning => {
                "Okiddo Kids can only be taken off while it is running. Sign in to the child's account, then try again."
            }
        }
    }

    fn arabic(self) -> &'static str {
        match self {
            Self::Ready => {
                "سيتابع Okiddo Kids حساب Windows هذا:\n\n{}\n\nيبدأ مع Windows. بعد انضمام أحد الوالدين، لا يزيله إلا أحد الوالدين."
            }
            Self::ReadyAdministrator => {
                "سيتابع Okiddo Kids حساب Windows هذا:\n\n{}\n\nهذا حساب مسؤول، لذا يستطيع من يستخدمه إزالة Okiddo Kids. ليبقى، اجعله حساباً عادياً من إعدادات Windows، واحتفظ بكلمة مرور المسؤول لنفسك."
            }
            Self::Installed => "أصبح Okiddo Kids جاهزاً. امسح الرمز في نافذته باستخدام Okiddo على هاتفك.",
            Self::Older => "يوجد إصدار أحدث من Okiddo Kids على هذا الكمبيوتر.",
            Self::Failed => "لم ينجح ذلك. لم يُفقد شيء: حاول مرة أخرى.\n\n{}",
            Self::TakeOff => "هل تريد إزالة Okiddo Kids من هذا الكمبيوتر؟",
            Self::TakenOff => "أُزيل Okiddo Kids من هذا الكمبيوتر.",
            Self::AskAParent => {
                "أحد الوالدين يتابع هذا الكمبيوتر. أزله أولاً من Okiddo على هاتف أحد الوالدين، ثم حاول مرة أخرى."
            }
            Self::NotRunning => "لا يمكن إزالة Okiddo Kids إلا أثناء عمله. سجّل الدخول إلى حساب الطفل، ثم حاول مرة أخرى.",
        }
    }

    /// Shows it. True when the answer is OK.
    pub fn show(self, detail: &str) -> bool {
        let arabic = unsafe { GetUserDefaultUILanguage() } & 0x3ff == ARABIC;
        let text = if arabic { self.arabic() } else { self.english() };
        let asks = matches!(self, Self::Ready | Self::ReadyAdministrator | Self::TakeOff);
        let calm = matches!(self, Self::Ready | Self::Installed | Self::TakeOff | Self::TakenOff);
        let mut how: MESSAGEBOX_STYLE = MB_SETFOREGROUND
            | if asks { MB_OKCANCEL } else { MB_OK }
            | if calm { MB_ICONINFORMATION } else { MB_ICONWARNING };
        if arabic {
            how |= MB_RTLREADING | MB_RIGHT;
        }
        let text = HSTRING::from(text.replace("{}", detail).trim_end());
        unsafe { MessageBoxW(None, &text, w!("Okiddo Kids"), how) == IDOK }
    }
}
