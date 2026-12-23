import { Button } from "../ui/Button";
import { Card } from "../ui/Card";
import { CachedAvatar } from "../CachedAvatar";
import { PublicAccount } from "../../api";
import { PrivacyIndicator, TrashIcon } from "./AccountIcons";

export function AccountRow({
  account,
  isActive,
  onUse,
  onRemove,
}: {
  account: PublicAccount;
  isActive: boolean;
  onUse: () => void;
  onRemove: () => void;
}) {
  return (
    <Card className={`account-row ${isActive ? "account-row--active" : ""}`} padding="sm">
      <CachedAvatar className="account-row__avatar" username={account.username} loading="lazy" />
      <div className="account-row__name">
        <span>{account.username}</span>
        <span className="account-row__uuid">
          <span className="account-row__uuid-value">{account.mcUuid}</span>
          <PrivacyIndicator />
        </span>
      </div>

      {isActive ? (
        <span className="account-row__tag">Activa</span>
      ) : (
        <Button size="sm" variant="secondary" onClick={onUse}>
          Usar
        </Button>
      )}

      <button
        type="button"
        className="account-row__remove"
        onClick={onRemove}
        title="Quitar cuenta"
      >
        <TrashIcon />
      </button>
    </Card>
  );
}
