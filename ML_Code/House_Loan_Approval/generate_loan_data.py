"""
Synthetic home-loan applications in the same schema as the well-known
"Loan Prediction" (Dream Housing Finance) Kaggle dataset.

Approval is driven mainly by credit history and affordability (EMI vs income),
with smaller effects from employment, property area, education and dependents,
plus random noise (underwriter judgement). Missing values follow the original's pattern.

Run:  python generate_loan_data.py --n 2500 --seed 7 --out loan_data.csv
"""
import argparse
import numpy as np
import pandas as pd


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--n", type=int, default=2500)
    ap.add_argument("--seed", type=int, default=7)
    ap.add_argument("--out", default="loan_data.csv")
    a = ap.parse_args()
    rng = np.random.default_rng(a.seed)
    n = a.n

    gender = rng.choice(["Male", "Female"], n, p=[0.81, 0.19])
    married = rng.choice(["Yes", "No"], n, p=[0.65, 0.35])
    dependents = np.where(married == "Yes",
                          rng.choice(["0", "1", "2", "3+"], n, p=[0.45, 0.22, 0.22, 0.11]),
                          rng.choice(["0", "1", "2", "3+"], n, p=[0.80, 0.12, 0.05, 0.03]))
    education = rng.choice(["Graduate", "Not Graduate"], n, p=[0.78, 0.22])
    self_emp = rng.choice(["No", "Yes"], n, p=[0.86, 0.14])
    area = rng.choice(["Semiurban", "Urban", "Rural"], n, p=[0.38, 0.33, 0.29])

    # Monthly income (right-skewed), graduates and urban applicants earn more
    base = rng.lognormal(mean=8.25, sigma=0.55, size=n)
    base *= np.where(education == "Graduate", 1.25, 0.85)
    base *= np.where(area == "Urban", 1.15, np.where(area == "Rural", 0.9, 1.0))
    base *= np.where(self_emp == "Yes", rng.lognormal(0.1, 0.5, n), 1.0)  # more variable
    applicant_income = np.round(base).astype(int)

    has_co = (married == "Yes") & (rng.random(n) < 0.7) | (rng.random(n) < 0.15)
    co_income = np.where(has_co, np.round(rng.lognormal(7.4, 0.6, n)), 0).astype(int)

    total = applicant_income + co_income
    # Loan amount in thousands, loosely tied to income
    loan_amount = np.clip(np.round(total * rng.lognormal(-3.55, 0.35, n)), 9, 700).astype(float)
    term = rng.choice([360, 180, 480, 300, 240, 120, 84, 60, 36, 12], n,
                      p=[0.83, 0.07, 0.03, 0.02, 0.01, 0.01, 0.01, 0.01, 0.005, 0.005]).astype(float)

    # Credit history: 1 = meets guidelines. Slightly worse for low income.
    p_good = np.clip(0.86 + 0.03 * np.log(total / 5000), 0.6, 0.95)
    credit = (rng.random(n) < p_good).astype(float)

    # ---- approval logic (hidden "true" underwriting) ----
    rate = 0.0075                                            # ~9% p.a. monthly
    emi = loan_amount * 1000 * rate * (1 + rate) ** term / ((1 + rate) ** term - 1)
    foir = emi / total                                       # share of income spent on EMI
    dep_num = pd.Series(dependents).replace("3+", "3").astype(int).values

    logit = (
        -2.6
        + 4.2 * credit                                       # dominant factor
        - 6.0 * np.clip(foir - 0.35, 0, None)                # unaffordable EMIs hurt
        + 0.6 * (area == "Semiurban") - 0.35 * (area == "Rural")
        + 0.25 * (education == "Graduate")
        - 0.30 * (self_emp == "Yes")
        + 0.30 * (married == "Yes")
        - 0.12 * dep_num
        + 0.25 * np.log1p(co_income) / 8
        + rng.normal(0, 0.6, n)                              # underwriter noise
    )
    approved = rng.random(n) < 1 / (1 + np.exp(-logit))

    df = pd.DataFrame({
        "Loan_ID": [f"LP{100000 + i}" for i in range(n)],
        "Gender": gender, "Married": married, "Dependents": dependents,
        "Education": education, "Self_Employed": self_emp,
        "ApplicantIncome": applicant_income, "CoapplicantIncome": co_income,
        "LoanAmount": loan_amount, "Loan_Amount_Term": term,
        "Credit_History": credit, "Property_Area": area,
        "Loan_Status": np.where(approved, "Y", "N"),
    })

    # Missing values, similar rates to the original dataset
    for col, rate_missing in {"Gender": 0.02, "Married": 0.005, "Dependents": 0.025,
                              "Self_Employed": 0.05, "LoanAmount": 0.035,
                              "Loan_Amount_Term": 0.023, "Credit_History": 0.08}.items():
        df.loc[rng.random(n) < rate_missing, col] = np.nan

    df.to_csv(a.out, index=False)
    print(df.shape, df["Loan_Status"].value_counts(normalize=True).round(3).to_dict())
    print(df.isna().sum()[df.isna().sum() > 0].to_dict())


if __name__ == "__main__":
    main()
